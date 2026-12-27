#include <linux/module.h>
#include <linux/build-salt.h>
#include <linux/vermagic.h>
#include <linux/compiler.h>

BUILD_SALT;

MODULE_INFO(vermagic, VERMAGIC_STRING);
MODULE_INFO(name, KBUILD_MODNAME);

__visible struct module __this_module
__attribute__((section(".gnu.linkonce.this_module"))) = {
	.name = KBUILD_MODNAME,
	.init = init_module,
#ifdef CONFIG_MODULE_UNLOAD
	.exit = cleanup_module,
#endif
	.arch = MODULE_ARCH_INIT,
};

#ifdef CONFIG_RETPOLINE
MODULE_INFO(retpoline, "Y");
#endif

static const struct modversion_info ____versions[]
__used
__attribute__((section("__versions"))) = {
	{ 0x52d6a89c, "module_layout" },
	{ 0x40a9b349, "vzalloc" },
	{ 0x999e8297, "vfree" },
	{ 0x42600520, "unregister_kprobe" },
	{ 0x2d3385d3, "system_wq" },
	{ 0x1000e51, "schedule" },
	{ 0x8060002, "register_kprobe" },
	{ 0xaeca7f89, "queue_delayed_work_on" },
	{ 0x7c32d0f0, "printk" },
	{ 0x8c26d495, "prepare_to_wait_event" },
	{ 0xa6093a32, "mutex_unlock" },
	{ 0x41aed6e7, "mutex_lock" },
	{ 0xf9a482f9, "msleep" },
	{ 0xe1eccd26, "misc_register" },
	{ 0x1719291d, "misc_deregister" },
	{ 0xdcb764ad, "memset" },
	{ 0xfe487975, "init_wait_entry" },
	{ 0x79cf5987, "init_timer_key" },
	{ 0x92540fbf, "finish_wait" },
	{ 0xb12cbacb, "fb_unregister_client" },
	{ 0x80d68d3e, "fb_register_client" },
	{ 0x253af43d, "delayed_work_timer_fn" },
	{ 0x5c1c3eb4, "cpu_hwcaps" },
	{ 0x552e51da, "cpu_hwcap_keys" },
	{ 0xec306b1c, "cancel_delayed_work_sync" },
	{ 0x52da2b65, "arm64_const_caps_ready" },
	{ 0x3eeb2322, "__wake_up" },
	{ 0x8f678b07, "__stack_chk_guard" },
	{ 0xf0fdf6cb, "__stack_chk_fail" },
	{ 0xaf507de1, "__arch_copy_from_user" },
};

static const char __module_depends[]
__used
__attribute__((section(".modinfo"))) =
"depends=";

