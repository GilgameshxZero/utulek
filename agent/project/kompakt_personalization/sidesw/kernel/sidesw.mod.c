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
	{ 0x57e2decf, "unregister_kretprobe" },
	{ 0x42600520, "unregister_kprobe" },
	{ 0x4ca9669f, "scnprintf" },
	{ 0x3244356f, "register_kretprobe" },
	{ 0x8060002, "register_kprobe" },
	{ 0x7c32d0f0, "printk" },
	{ 0xdcb764ad, "memset" },
	{ 0x2276db98, "kstrtoint" },
	{ 0x8f678b07, "__stack_chk_guard" },
	{ 0xf0fdf6cb, "__stack_chk_fail" },
};

static const char __module_depends[]
__used
__attribute__((section(".modinfo"))) =
"depends=";

