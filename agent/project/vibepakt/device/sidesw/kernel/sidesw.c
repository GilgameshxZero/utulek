/* sidesw: keep camera hardware enabled while the Offline+ side switch is
 * repurposed to silent/DND mode.
 *
 * The irq_key driver sets irq_key_state=1 and hwswitch_camera_is_permitted=0
 * whenever the switch is in the offline position.  When userspace selects a
 * non-offline sidesw profile (mode=1), reset those state variables after every
 * switch event so Android's camera stack still sees the camera as permitted.
 * mode=2 restores the stock locked state for the offline profile.
 */
#include <linux/module.h>
#include <linux/init.h>
#include <linux/kernel.h>
#include <linux/kprobes.h>
#include <linux/kallsyms.h>
#include <linux/moduleparam.h>
#include <linux/types.h>

static int sidesw_mode;
static int *p_irq_key_state;
static unsigned int *p_hwswitch_camera_is_permitted;
static int *p_camera_gpio_state;
static void (*p_hwswitch_control_vcama_by_gpio168)(bool);
static struct kretprobe sidesw_kretprobe;

static void sidesw_force_allow(void)
{
	if (p_irq_key_state)
		WRITE_ONCE(*p_irq_key_state, 0);
	if (p_hwswitch_camera_is_permitted)
		WRITE_ONCE(*p_hwswitch_camera_is_permitted, 1u);
	if (p_camera_gpio_state)
		WRITE_ONCE(*p_camera_gpio_state, 1);
}

static void sidesw_force_locked(void)
{
	if (p_irq_key_state)
		WRITE_ONCE(*p_irq_key_state, 1);
	if (p_hwswitch_camera_is_permitted)
		WRITE_ONCE(*p_hwswitch_camera_is_permitted, 0u);
	if (p_camera_gpio_state)
		WRITE_ONCE(*p_camera_gpio_state, 0);
	if (p_hwswitch_control_vcama_by_gpio168)
		p_hwswitch_control_vcama_by_gpio168(false);
}

static int sidesw_buttons_timer_ret(struct kretprobe_instance *ri,
				    struct pt_regs *regs)
{
	if (READ_ONCE(sidesw_mode) == 1)
		sidesw_force_allow();
	return 0;
}

static int sidesw_mode_set(const char *val, const struct kernel_param *kp)
{
	int mode;
	int ret = kstrtoint(val, 10, &mode);

	if (ret)
		return ret;
	if (mode < 0 || mode > 2)
		return -EINVAL;

	WRITE_ONCE(sidesw_mode, mode);
	if (mode == 1)
		sidesw_force_allow();
	else if (mode == 2)
		sidesw_force_locked();
	return 0;
}

static int sidesw_mode_get(char *buf, const struct kernel_param *kp)
{
	return scnprintf(buf, PAGE_SIZE, "%d\n", READ_ONCE(sidesw_mode));
}

static const struct kernel_param_ops sidesw_mode_ops = {
	.set = sidesw_mode_set,
	.get = sidesw_mode_get,
};

module_param_cb(mode, &sidesw_mode_ops, &sidesw_mode, 0644);

static unsigned long sidesw_lookup_sym(const char *name)
{
	struct kprobe kp;
	unsigned long (*lookup)(const char *name);
	int ret;

	memset(&kp, 0, sizeof(kp));
	kp.symbol_name = "kallsyms_lookup_name";
	ret = register_kprobe(&kp);
	if (ret < 0)
		return 0;
	lookup = (void *)kp.addr;
	unregister_kprobe(&kp);
	return lookup(name);
}

static int __init sidesw_init(void)
{
	unsigned long addr;

	addr = sidesw_lookup_sym("irq_key_state");
	p_irq_key_state = (int *)addr;
	addr = sidesw_lookup_sym("hwswitch_camera_is_permitted");
	p_hwswitch_camera_is_permitted = (unsigned int *)addr;
	addr = sidesw_lookup_sym("camera_gpio_state");
	p_camera_gpio_state = (int *)addr;
	addr = sidesw_lookup_sym("hwswitch_control_vcama_by_gpio168");
	p_hwswitch_control_vcama_by_gpio168 = (void *)addr;

	if (!p_irq_key_state || !p_hwswitch_camera_is_permitted) {
		pr_err("sidesw: required symbols not found\n");
		return -ENOENT;
	}

	memset(&sidesw_kretprobe, 0, sizeof(sidesw_kretprobe));
	sidesw_kretprobe.kp.symbol_name = "buttons_timer_function1";
	sidesw_kretprobe.handler = sidesw_buttons_timer_ret;
	sidesw_kretprobe.maxactive = 20;

	if (register_kretprobe(&sidesw_kretprobe) < 0)
		pr_warn("sidesw: kretprobe on buttons_timer_function1 failed\n");
	else
		pr_info("sidesw: loaded (kretprobe active)\n");
	return 0;
}

static void __exit sidesw_exit(void)
{
	unregister_kretprobe(&sidesw_kretprobe);
	pr_info("sidesw: unloaded\n");
}

module_init(sidesw_init);
module_exit(sidesw_exit);

MODULE_LICENSE("GPL");
MODULE_DESCRIPTION("Kompakt side switch silent-mode hardware gate override");
