/* kclock: supplies the Mudita Kompakt screen-off clock image to meink.
 *
 * Userspace writes a 480x800 RGBA frame (already rotated for the panel) to
 * /dev/kclock.  After meink's own framebuffer blank handler runs, this module
 * writes that frame to the e-ink panel.  KCLOCK_IOC_REFRESH is the extension
 * point for periodic refresh while the display is off.
 */
#include <linux/module.h>
#include <linux/init.h>
#include <linux/miscdevice.h>
#include <linux/fs.h>
#include <linux/uaccess.h>
#include <linux/vmalloc.h>
#include <linux/mutex.h>
#include <linux/delay.h>
#include <linux/fb.h>
#include <linux/notifier.h>
#include <linux/kallsyms.h>
#include <linux/kprobes.h>
#include <linux/ioctl.h>
#include <linux/string.h>
#include <linux/poll.h>
#include <linux/wait.h>
#include <linux/sched.h>

#include "../kclock_ioctl.h"

#define IMG_SIZE KCLOCK_IMG_SIZE

typedef int (*meink_open_t)(void *drv, int arg);
typedef int (*meink_clear_t)(void *drv, int arg, int flags);
typedef int (*meink_write_image_t)(void *drv, const void *image);
typedef int (*meink_close_t)(void *drv);

static unsigned char *kclock_image;
static bool kclock_valid;
static DEFINE_MUTEX(kclock_lock);
static struct notifier_block kclock_fb_nb;
static bool kclock_display_off;
static unsigned int kclock_events;
static DECLARE_WAIT_QUEUE_HEAD(kclock_wait);

static void **g_einkDrv_addr;
static meink_open_t p_MeinkOpen;
static meink_clear_t p_MeinkClearScreen;
static meink_write_image_t p_MeinkWriteImage;
static meink_close_t p_MeinkClose;

/* Must be called with kclock_lock held. */
static void *kclock_drv_locked(void)
{
	if (!kclock_valid || !g_einkDrv_addr || !*g_einkDrv_addr || !kclock_image)
		return NULL;
	return *g_einkDrv_addr;
}

/* Must be called with kclock_lock held. */
static int kclock_draw_locked(void *drv, bool clear)
{
	int ret;

	p_MeinkOpen(drv, 0);
	if (clear) {
		p_MeinkClearScreen(drv, 0, 0);
		p_MeinkClearScreen(drv, 1, 0);
	}
	ret = p_MeinkWriteImage(drv, kclock_image);
	msleep(800);
	p_MeinkClose(drv);
	return ret;
}

/* Redraw the stored frame on an already powered-down panel. */
static void kclock_refresh_locked(bool clear)
{
	void *drv = kclock_drv_locked();
	int ret;

	if (!drv)
		return;
	ret = kclock_draw_locked(drv, clear);
	if (clear)
		pr_info("kclock: image drawn (%d)\n", ret);
	else
		pr_info("kclock: refreshed write=%d\n", ret);
}

static int kclock_fb_notify(struct notifier_block *nb, unsigned long action, void *data)
{
	struct fb_event *ev = data;
	int blank;

	if (action != FB_EARLY_EVENT_BLANK && action != FB_EVENT_BLANK)
		return NOTIFY_OK;
	if (!ev || !ev->data)
		return NOTIFY_OK;
	blank = *(int *)ev->data;

	if (blank == FB_BLANK_POWERDOWN) {
		if (action != FB_EVENT_BLANK)
			return NOTIFY_OK;
		mutex_lock(&kclock_lock);
		kclock_display_off = true;
		kclock_events++;
		mutex_unlock(&kclock_lock);
		wake_up_interruptible_all(&kclock_wait);
	} else if (blank == FB_BLANK_UNBLANK) {
		bool changed = false;

		mutex_lock(&kclock_lock);
		if (kclock_display_off) {
			kclock_display_off = false;
			kclock_events++;
			changed = true;
		}
		mutex_unlock(&kclock_lock);
		if (changed)
			wake_up_interruptible_all(&kclock_wait);
	}
	return NOTIFY_OK;
}

static ssize_t kclock_write(struct file *file, const char __user *ubuf,
			    size_t count, loff_t *ppos)
{
	if (*ppos != 0 || count != IMG_SIZE)
		return -EINVAL;
	mutex_lock(&kclock_lock);
	if (!kclock_image) {
		mutex_unlock(&kclock_lock);
		return -ENOMEM;
	}
	if (copy_from_user(kclock_image, ubuf, IMG_SIZE)) {
		mutex_unlock(&kclock_lock);
		return -EFAULT;
	}
	if (!kclock_valid)
		pr_info("kclock: frame received\n");
	kclock_valid = true;
	mutex_unlock(&kclock_lock);
	*ppos += count;
	return count;
}

static long kclock_ioctl(struct file *file, unsigned int cmd, unsigned long arg)
{
	if (cmd == KCLOCK_IOC_REFRESH || cmd == KCLOCK_IOC_REFRESH_CLEAR) {
		long ret = 0;

		mutex_lock(&kclock_lock);
		if (!kclock_display_off)
			ret = -EBUSY;
		else
			kclock_refresh_locked(cmd == KCLOCK_IOC_REFRESH_CLEAR);
		mutex_unlock(&kclock_lock);
		return ret;
	}
	if (cmd == KCLOCK_IOC_GET_STATE)
		return READ_ONCE(kclock_display_off) ? 1 : 0;
	return -ENOTTY;
}

static ssize_t kclock_read(struct file *file, char __user *ubuf, size_t count,
			   loff_t *ppos)
{
	unsigned char state;
	int ret;

	if (count < 1)
		return -EINVAL;
	if (file->f_flags & O_NONBLOCK) {
		if (!READ_ONCE(kclock_events))
			return -EAGAIN;
	}
	ret = wait_event_interruptible(kclock_wait, READ_ONCE(kclock_events) != 0);
	if (ret)
		return ret;
	mutex_lock(&kclock_lock);
	kclock_events = 0;
	state = kclock_display_off ? 1 : 0;
	mutex_unlock(&kclock_lock);
	if (put_user(state, (unsigned char __user *)ubuf))
		return -EFAULT;
	return 1;
}

static __poll_t kclock_poll(struct file *file, poll_table *wait)
{
	poll_wait(file, &kclock_wait, wait);
	if (READ_ONCE(kclock_events))
		return POLLIN | POLLRDNORM;
	return 0;
}

static loff_t kclock_llseek(struct file *file, loff_t offset, int whence)
{
	if (whence != SEEK_SET || offset != 0)
		return -EINVAL;
	file->f_pos = 0;
	return 0;
}

static const struct file_operations kclock_fops = {
	.owner = THIS_MODULE,
	.llseek = kclock_llseek,
	.write = kclock_write,
	.read = kclock_read,
	.poll = kclock_poll,
	.unlocked_ioctl = kclock_ioctl,
};

static struct miscdevice kclock_dev = {
	.minor = MISC_DYNAMIC_MINOR,
	.name = "kclock",
	.fops = &kclock_fops,
	.mode = 0666,
};

static unsigned long (*kclock_kallsyms_lookup_name)(const char *name);

static unsigned long kclock_lookup_sym(const char *name)
{
	struct kprobe kp;
	int ret;

	/* kallsyms_lookup_name is not exported on this kernel; resolve it via
	 * a temporary kprobe, then use it for the (non-exported) meink symbols. */
	if (!kclock_kallsyms_lookup_name) {
		memset(&kp, 0, sizeof(kp));
		kp.symbol_name = "kallsyms_lookup_name";
		ret = register_kprobe(&kp);
		if (ret < 0) {
			pr_err("kclock: kprobe lookup of kallsyms_lookup_name failed: %d\n", ret);
			return 0;
		}
		kclock_kallsyms_lookup_name = (void *)kp.addr;
		unregister_kprobe(&kp);
	}
	return kclock_kallsyms_lookup_name ? kclock_kallsyms_lookup_name(name) : 0;
}

static int __init kclock_init(void)
{
	int ret;

	g_einkDrv_addr = (void **)kclock_lookup_sym("g_einkDrv");
	p_MeinkOpen = (meink_open_t)kclock_lookup_sym("MeinkOpen");
	p_MeinkClearScreen = (meink_clear_t)kclock_lookup_sym("MeinkClearScreen");
	p_MeinkWriteImage = (meink_write_image_t)kclock_lookup_sym("MeinkWriteImage");
	p_MeinkClose = (meink_close_t)kclock_lookup_sym("MeinkClose");

	if (!g_einkDrv_addr || !p_MeinkOpen || !p_MeinkClearScreen ||
	    !p_MeinkWriteImage || !p_MeinkClose) {
		pr_err("kclock: meink symbols not found\n");
		return -ENOENT;
	}

	kclock_image = vzalloc(IMG_SIZE);
	if (!kclock_image)
		return -ENOMEM;

	kclock_fb_nb.notifier_call = kclock_fb_notify;
	kclock_fb_nb.priority = 0;
	ret = fb_register_client(&kclock_fb_nb);
	if (ret) {
		vfree(kclock_image);
		kclock_image = NULL;
		return ret;
	}

	ret = misc_register(&kclock_dev);
	if (ret) {
		fb_unregister_client(&kclock_fb_nb);
		vfree(kclock_image);
		kclock_image = NULL;
		return ret;
	}

	pr_info("kclock: loaded\n");
	return 0;
}

static void __exit kclock_exit(void)
{
	misc_deregister(&kclock_dev);
	fb_unregister_client(&kclock_fb_nb);
	vfree(kclock_image);
	kclock_image = NULL;
}

module_init(kclock_init);
module_exit(kclock_exit);

MODULE_LICENSE("GPL");
MODULE_DESCRIPTION("Kompakt e-ink screen-off clock image bridge");
