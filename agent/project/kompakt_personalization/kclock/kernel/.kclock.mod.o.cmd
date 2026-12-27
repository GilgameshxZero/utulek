cmd_/home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel/kclock.mod.o := clang -Wp,-MD,/home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel/.kclock.mod.o.d -nostdinc -isystem /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/clang-r383902/lib64/clang/11.0.1/include -I/home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include -I./arch/arm64/include/generated  -I/home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include -I/home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/drivers/misc/mediatek/include -I./include -I/home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi -I./arch/arm64/include/generated/uapi -I/home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi -I./include/generated/uapi -include /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/kconfig.h -include /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/compiler_types.h  -I/home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel -I/home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel -D__KERNEL__ -mlittle-endian -DKASAN_SHADOW_SCALE_SHIFT=3 -Qunused-arguments -Wall -Wundef -Wstrict-prototypes -Wno-trigraphs -fno-strict-aliasing -fno-common -fshort-wchar -Werror-implicit-function-declaration -Werror=return-type -Wno-format-security -std=gnu89 --target=aarch64-linux-gnu --prefix=aarch64-linux-gnu- --gcc-toolchain=/ -Werror=unknown-warning-option -fno-PIE -mgeneral-regs-only -DCONFIG_AS_LSE=1 -fno-asynchronous-unwind-tables -DKASAN_SHADOW_SCALE_SHIFT=3 -fno-delete-null-pointer-checks -Wno-int-in-bool-context -Wno-address-of-packed-member -O2 -Wframe-larger-than=2048 -fstack-protector-strong -Wno-format-invalid-specifier -Wno-gnu -Wno-tautological-compare -mno-global-merge -Wno-unused-const-variable -fno-omit-frame-pointer -fno-optimize-sibling-calls -g -Wdeclaration-after-statement -Wno-pointer-sign -Wno-array-bounds -fno-strict-overflow -fno-merge-all-constants -fno-stack-check -Werror=implicit-int -Werror=strict-prototypes -Werror=date-time -Werror=incompatible-pointer-types -fmacro-prefix-map=/home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/= -Wno-initializer-overrides -Wno-unused-value -Wno-format -Wno-sign-compare -Wno-format-zero-length -Wno-uninitialized  -DKBUILD_BASENAME='"kclock.mod"' -DKBUILD_MODNAME='"kclock"' -DMODULE  -c -o /home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel/kclock.mod.o /home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel/kclock.mod.c

source_/home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel/kclock.mod.o := /home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel/kclock.mod.c

deps_/home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel/kclock.mod.o := \
    $(wildcard include/config/module/unload.h) \
    $(wildcard include/config/retpoline.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/kconfig.h \
    $(wildcard include/config/cpu/big/endian.h) \
    $(wildcard include/config/booger.h) \
    $(wildcard include/config/foo.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/compiler_types.h \
    $(wildcard include/config/have/arch/compiler/h.h) \
    $(wildcard include/config/enable/must/check.h) \
    $(wildcard include/config/arch/supports/optimized/inlining.h) \
    $(wildcard include/config/optimize/inlining.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/compiler-clang.h \
    $(wildcard include/config/lto/clang.h) \
    $(wildcard include/config/ftrace/mcount/record.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/module.h \
    $(wildcard include/config/modules.h) \
    $(wildcard include/config/sysfs.h) \
    $(wildcard include/config/modules/tree/lookup.h) \
    $(wildcard include/config/livepatch.h) \
    $(wildcard include/config/cfi/clang.h) \
    $(wildcard include/config/unused/symbols.h) \
    $(wildcard include/config/generic/bug.h) \
    $(wildcard include/config/kallsyms.h) \
    $(wildcard include/config/smp.h) \
    $(wildcard include/config/tracepoints.h) \
    $(wildcard include/config/jump/label.h) \
    $(wildcard include/config/tracing.h) \
    $(wildcard include/config/event/tracing.h) \
    $(wildcard include/config/constructors.h) \
    $(wildcard include/config/function/error/injection.h) \
    $(wildcard include/config/strict/module/rwx.h) \
    $(wildcard include/config/module/sig.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/list.h \
    $(wildcard include/config/debug/list.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/types.h \
    $(wildcard include/config/have/uid16.h) \
    $(wildcard include/config/uid16.h) \
    $(wildcard include/config/lbdaf.h) \
    $(wildcard include/config/arch/dma/addr/t/64bit.h) \
    $(wildcard include/config/phys/addr/t/64bit.h) \
    $(wildcard include/config/64bit.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/types.h \
  arch/arm64/include/generated/uapi/asm/types.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/types.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/int-ll64.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/int-ll64.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi/asm/bitsperlong.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitsperlong.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/bitsperlong.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/posix_types.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/stddef.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/stddef.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi/asm/posix_types.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/posix_types.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/poison.h \
    $(wildcard include/config/illegal/pointer/value.h) \
    $(wildcard include/config/page/poisoning/zero.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/const.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/vdso/const.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/const.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/kernel.h \
    $(wildcard include/config/preempt/voluntary.h) \
    $(wildcard include/config/debug/atomic/sleep.h) \
    $(wildcard include/config/mmu.h) \
    $(wildcard include/config/prove/locking.h) \
    $(wildcard include/config/arch/has/refcount.h) \
    $(wildcard include/config/panic/timeout.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/clang-r383902/lib64/clang/11.0.1/include/stdarg.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/linkage.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/stringify.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/export.h \
    $(wildcard include/config/modversions.h) \
    $(wildcard include/config/module/rel/crcs.h) \
    $(wildcard include/config/have/arch/prel32/relocations.h) \
    $(wildcard include/config/trim/unused/ksyms.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/compiler.h \
    $(wildcard include/config/trace/branch/profiling.h) \
    $(wildcard include/config/profile/all/branches.h) \
    $(wildcard include/config/stack/validation.h) \
    $(wildcard include/config/debug/entry.h) \
    $(wildcard include/config/kasan.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/barrier.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/barrier.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/kasan-checks.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/linkage.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/bitops.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/bits.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/vdso/bits.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/bitops.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/builtin-__ffs.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/builtin-ffs.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/builtin-__fls.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/builtin-fls.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/ffz.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/fls64.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/find.h \
    $(wildcard include/config/generic/find/first/bit.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/sched.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/hweight.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/arch_hweight.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/const_hweight.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/atomic.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/atomic.h \
    $(wildcard include/config/generic/atomic64.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/atomic.h \
    $(wildcard include/config/arm64/lse/atomics.h) \
    $(wildcard include/config/as/lse.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/lse.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/alternative.h \
    $(wildcard include/config/arm64/uao.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/cpucaps.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/insn.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/init.h \
    $(wildcard include/config/strict/kernel/rwx.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/atomic_lse.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/cmpxchg.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/build_bug.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/atomic-long.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/lock.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/non-atomic.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/le.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi/asm/byteorder.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/byteorder/little_endian.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/byteorder/little_endian.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/swab.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/swab.h \
  arch/arm64/include/generated/uapi/asm/swab.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/swab.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/byteorder/generic.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bitops/ext2-atomic-setbit.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/log2.h \
    $(wildcard include/config/arch/has/ilog2/u32.h) \
    $(wildcard include/config/arch/has/ilog2/u64.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/typecheck.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/printk.h \
    $(wildcard include/config/mtk/aee/feature.h) \
    $(wildcard include/config/log/too/much/warning.h) \
    $(wildcard include/config/printk/mtk/uart/console.h) \
    $(wildcard include/config/message/loglevel/default.h) \
    $(wildcard include/config/console/loglevel/default.h) \
    $(wildcard include/config/console/loglevel/quiet.h) \
    $(wildcard include/config/early/printk.h) \
    $(wildcard include/config/printk/nmi.h) \
    $(wildcard include/config/printk.h) \
    $(wildcard include/config/dynamic/debug.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/kern_levels.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/cache.h \
    $(wildcard include/config/arch/has/cache/line/size.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/kernel.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/sysinfo.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/cache.h \
    $(wildcard include/config/kasan/sw/tags.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/cputype.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/sysreg.h \
    $(wildcard include/config/broken/gas/inst.h) \
    $(wildcard include/config/arm64/pa/bits/52.h) \
    $(wildcard include/config/arm64/4k/pages.h) \
    $(wildcard include/config/arm64/16k/pages.h) \
    $(wildcard include/config/arm64/64k/pages.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/compiler.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/dynamic_debug.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/limits.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/limits.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/vdso/limits.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/stat.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/stat.h \
    $(wildcard include/config/compat.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi/asm/stat.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/stat.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/compat_time.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/time64.h \
    $(wildcard include/config/64bit/time.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/math64.h \
    $(wildcard include/config/arch/supports/int128.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/vdso/math64.h \
  arch/arm64/include/generated/asm/div64.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/div64.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/vdso/time64.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/time.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/compat.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/sched.h \
    $(wildcard include/config/virt/cpu/accounting/native.h) \
    $(wildcard include/config/sched/info.h) \
    $(wildcard include/config/schedstats.h) \
    $(wildcard include/config/fair/group/sched.h) \
    $(wildcard include/config/rt/group/sched.h) \
    $(wildcard include/config/uclamp/task.h) \
    $(wildcard include/config/uclamp/buckets/count.h) \
    $(wildcard include/config/thread/info/in/task.h) \
    $(wildcard include/config/mtk/sched/cpu/prefer.h) \
    $(wildcard include/config/cgroup/sched.h) \
    $(wildcard include/config/preempt/notifiers.h) \
    $(wildcard include/config/blk/dev/io/trace.h) \
    $(wildcard include/config/preempt/rcu.h) \
    $(wildcard include/config/tasks/rcu.h) \
    $(wildcard include/config/psi.h) \
    $(wildcard include/config/memcg.h) \
    $(wildcard include/config/memcg/kmem.h) \
    $(wildcard include/config/compat/brk.h) \
    $(wildcard include/config/cgroups.h) \
    $(wildcard include/config/blk/cgroup.h) \
    $(wildcard include/config/stackprotector.h) \
    $(wildcard include/config/arch/has/scaled/cputime.h) \
    $(wildcard include/config/cpu/freq/times.h) \
    $(wildcard include/config/virt/cpu/accounting/gen.h) \
    $(wildcard include/config/no/hz/full.h) \
    $(wildcard include/config/posix/timers.h) \
    $(wildcard include/config/sysvipc.h) \
    $(wildcard include/config/detect/hung/task.h) \
    $(wildcard include/config/auditsyscall.h) \
    $(wildcard include/config/rt/mutexes.h) \
    $(wildcard include/config/mm/event/stat.h) \
    $(wildcard include/config/debug/mutexes.h) \
    $(wildcard include/config/trace/irqflags.h) \
    $(wildcard include/config/lockdep.h) \
    $(wildcard include/config/ubsan.h) \
    $(wildcard include/config/block.h) \
    $(wildcard include/config/task/xacct.h) \
    $(wildcard include/config/cpusets.h) \
    $(wildcard include/config/intel/rdt.h) \
    $(wildcard include/config/futex.h) \
    $(wildcard include/config/perf/events.h) \
    $(wildcard include/config/debug/preempt.h) \
    $(wildcard include/config/numa.h) \
    $(wildcard include/config/numa/balancing.h) \
    $(wildcard include/config/rseq.h) \
    $(wildcard include/config/task/delay/acct.h) \
    $(wildcard include/config/fault/injection.h) \
    $(wildcard include/config/latencytop.h) \
    $(wildcard include/config/function/graph/tracer.h) \
    $(wildcard include/config/kcov.h) \
    $(wildcard include/config/uprobes.h) \
    $(wildcard include/config/bcache.h) \
    $(wildcard include/config/vmap/stack.h) \
    $(wildcard include/config/security.h) \
    $(wildcard include/config/mtk/task/turbo.h) \
    $(wildcard include/config/arch/task/struct/on/stack.h) \
    $(wildcard include/config/preempt.h) \
    $(wildcard include/config/debug/rseq.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/sched.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/current.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/pid.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rculist.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rcupdate.h \
    $(wildcard include/config/rcu/stall/common.h) \
    $(wildcard include/config/rcu/nocb/cpu.h) \
    $(wildcard include/config/tree/rcu.h) \
    $(wildcard include/config/tiny/rcu.h) \
    $(wildcard include/config/debug/objects/rcu/head.h) \
    $(wildcard include/config/hotplug/cpu.h) \
    $(wildcard include/config/prove/rcu.h) \
    $(wildcard include/config/debug/lock/alloc.h) \
    $(wildcard include/config/rcu/boost.h) \
    $(wildcard include/config/arch/weak/release/acquire.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/irqflags.h \
    $(wildcard include/config/irqsoff/tracer.h) \
    $(wildcard include/config/preempt/tracer.h) \
    $(wildcard include/config/trace/irqflags/support.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/irqflags.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/ptrace.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi/asm/ptrace.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/hwcap.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi/asm/hwcap.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi/asm/sigcontext.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/bug.h \
    $(wildcard include/config/bug/on/data/corruption.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/bug.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/asm-bug.h \
    $(wildcard include/config/debug/bugverbose.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/brk-imm.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/bug.h \
    $(wildcard include/config/bug.h) \
    $(wildcard include/config/generic/bug/relative/pointers.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/ptrace.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/preempt.h \
    $(wildcard include/config/preempt/count.h) \
    $(wildcard include/config/trace/preempt/toggle.h) \
  arch/arm64/include/generated/asm/preempt.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/preempt.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/thread_info.h \
    $(wildcard include/config/have/arch/within/stack/frames.h) \
    $(wildcard include/config/hardened/usercopy.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/restart_block.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/errno.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/errno.h \
  arch/arm64/include/generated/uapi/asm/errno.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/errno.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/errno-base.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/thread_info.h \
    $(wildcard include/config/arm64/sw/ttbr0/pan.h) \
    $(wildcard include/config/shadow/call/stack.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/memory.h \
    $(wildcard include/config/arm64/va/bits.h) \
    $(wildcard include/config/debug/align/rodata.h) \
    $(wildcard include/config/blk/dev/initrd.h) \
    $(wildcard include/config/debug/virtual.h) \
    $(wildcard include/config/sparsemem/vmemmap.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/page-def.h \
    $(wildcard include/config/arm64/page/shift.h) \
    $(wildcard include/config/arm64/cont/shift.h) \
  arch/arm64/include/generated/asm/sizes.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/sizes.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/sizes.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/mmdebug.h \
    $(wildcard include/config/debug/vm.h) \
    $(wildcard include/config/debug/vm/pgflags.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/memory_model.h \
    $(wildcard include/config/flatmem.h) \
    $(wildcard include/config/discontigmem.h) \
    $(wildcard include/config/sparsemem.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/pfn.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/stack_pointer.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/bottom_half.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/lockdep.h \
    $(wildcard include/config/lock/stat.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/processor.h \
    $(wildcard include/config/kuser/helpers.h) \
    $(wildcard include/config/have/hw/breakpoint.h) \
    $(wildcard include/config/arm64/tagged/addr/abi.h) \
    $(wildcard include/config/gcc/plugin/stackleak.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/string.h \
    $(wildcard include/config/binary/printf.h) \
    $(wildcard include/config/fortify/source.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/string.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/string.h \
    $(wildcard include/config/arch/has/uaccess/flushcache.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/vdso/processor.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/vdso/processor.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/cpufeature.h \
    $(wildcard include/config/arm64/sve.h) \
    $(wildcard include/config/arm64/ssbd.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/jump_label.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/hw_breakpoint.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/virt.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/sections.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/sections.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/pgtable-hwdef.h \
    $(wildcard include/config/pgtable/levels.h) \
    $(wildcard include/config/arm64/pa/bits.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/fpsimd.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/cpumask.h \
    $(wildcard include/config/cpumask/offstack.h) \
    $(wildcard include/config/mtk/sched/extension.h) \
    $(wildcard include/config/debug/per/cpu/maps.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/threads.h \
    $(wildcard include/config/nr/cpus.h) \
    $(wildcard include/config/base/small.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/bitmap.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rcutree.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/wait.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/spinlock.h \
    $(wildcard include/config/debug/spinlock.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/spinlock_types.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/spinlock_types.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/qspinlock_types.h \
    $(wildcard include/config/paravirt.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/qrwlock_types.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rwlock_types.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/spinlock.h \
  arch/arm64/include/generated/asm/qrwlock.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/qrwlock.h \
  arch/arm64/include/generated/asm/qspinlock.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/qspinlock.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rwlock.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/spinlock_api_smp.h \
    $(wildcard include/config/inline/spin/lock.h) \
    $(wildcard include/config/inline/spin/lock/bh.h) \
    $(wildcard include/config/inline/spin/lock/irq.h) \
    $(wildcard include/config/inline/spin/lock/irqsave.h) \
    $(wildcard include/config/inline/spin/trylock.h) \
    $(wildcard include/config/inline/spin/trylock/bh.h) \
    $(wildcard include/config/uninline/spin/unlock.h) \
    $(wildcard include/config/inline/spin/unlock/bh.h) \
    $(wildcard include/config/inline/spin/unlock/irq.h) \
    $(wildcard include/config/inline/spin/unlock/irqrestore.h) \
    $(wildcard include/config/generic/lockbreak.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rwlock_api_smp.h \
    $(wildcard include/config/inline/read/lock.h) \
    $(wildcard include/config/inline/write/lock.h) \
    $(wildcard include/config/inline/read/lock/bh.h) \
    $(wildcard include/config/inline/write/lock/bh.h) \
    $(wildcard include/config/inline/read/lock/irq.h) \
    $(wildcard include/config/inline/write/lock/irq.h) \
    $(wildcard include/config/inline/read/lock/irqsave.h) \
    $(wildcard include/config/inline/write/lock/irqsave.h) \
    $(wildcard include/config/inline/read/trylock.h) \
    $(wildcard include/config/inline/write/trylock.h) \
    $(wildcard include/config/inline/read/unlock.h) \
    $(wildcard include/config/inline/write/unlock.h) \
    $(wildcard include/config/inline/read/unlock/bh.h) \
    $(wildcard include/config/inline/write/unlock/bh.h) \
    $(wildcard include/config/inline/read/unlock/irq.h) \
    $(wildcard include/config/inline/write/unlock/irq.h) \
    $(wildcard include/config/inline/read/unlock/irqrestore.h) \
    $(wildcard include/config/inline/write/unlock/irqrestore.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/sched/debug.h \
    $(wildcard include/config/sched/debug.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/wait.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/sem.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/sem.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/ipc.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/uidgid.h \
    $(wildcard include/config/multiuser.h) \
    $(wildcard include/config/user/ns.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/highuid.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rhashtable-types.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/mutex.h \
    $(wildcard include/config/mutex/spin/on/owner.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/osq_lock.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/debug_locks.h \
    $(wildcard include/config/debug/locking/api/selftests.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/workqueue.h \
    $(wildcard include/config/debug/objects/work.h) \
    $(wildcard include/config/freezer.h) \
    $(wildcard include/config/wq/watchdog.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/timer.h \
    $(wildcard include/config/debug/objects/timers.h) \
    $(wildcard include/config/no/hz/common.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/ktime.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/time.h \
    $(wildcard include/config/arch/uses/gettimeoffset.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/seqlock.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/time32.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/timex.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/timex.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/param.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi/asm/param.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/param.h \
    $(wildcard include/config/hz.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/param.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/timex.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/arch_timer.h \
    $(wildcard include/config/arm/arch/timer/ool/workaround.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/smp.h \
    $(wildcard include/config/up/late/init.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/llist.h \
    $(wildcard include/config/arch/have/nmi/safe/cmpxchg.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/smp.h \
    $(wildcard include/config/arm64/acpi/parking/protocol.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/percpu.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/percpu.h \
    $(wildcard include/config/have/setup/per/cpu/area.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/percpu-defs.h \
    $(wildcard include/config/debug/force/weak/per/cpu.h) \
    $(wildcard include/config/amd/mem/encrypt.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/clocksource/arm_arch_timer.h \
    $(wildcard include/config/arm/arch/timer.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/timecounter.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/timex.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/vdso/time32.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/vdso/time.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/jiffies.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/vdso/jiffies.h \
  include/generated/timeconst.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/vdso/ktime.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/timekeeping.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/timekeeping32.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/debugobjects.h \
    $(wildcard include/config/debug/objects.h) \
    $(wildcard include/config/debug/objects/free.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/android_kabi.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/ipc.h \
  arch/arm64/include/generated/uapi/asm/ipcbuf.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/ipcbuf.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/refcount.h \
    $(wildcard include/config/refcount/full.h) \
  arch/arm64/include/generated/uapi/asm/sembuf.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/sembuf.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/shm.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/page.h \
    $(wildcard include/config/have/arch/pfn/valid.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/personality.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/personality.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/pgtable-types.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/pgtable-nopud.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/pgtable-nop4d-hack.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/5level-fixup.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/getorder.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/shm.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/hugetlb_encode.h \
  arch/arm64/include/generated/uapi/asm/shmbuf.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/shmbuf.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/shmparam.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/shmparam.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/kcov.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/kcov.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/plist.h \
    $(wildcard include/config/debug/pi/list.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/hrtimer.h \
    $(wildcard include/config/high/res/timers.h) \
    $(wildcard include/config/time/low/res.h) \
    $(wildcard include/config/timerfd.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/hrtimer_defs.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rbtree.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/percpu.h \
    $(wildcard include/config/need/per/cpu/embed/first/chunk.h) \
    $(wildcard include/config/need/per/cpu/page/first/chunk.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/timerqueue.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/seccomp.h \
    $(wildcard include/config/seccomp.h) \
    $(wildcard include/config/have/arch/seccomp/filter.h) \
    $(wildcard include/config/seccomp/filter.h) \
    $(wildcard include/config/checkpoint/restore.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/seccomp.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/seccomp.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/unistd.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi/asm/unistd.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/unistd.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/unistd.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/seccomp.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/unistd.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/nodemask.h \
    $(wildcard include/config/highmem.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/numa.h \
    $(wildcard include/config/nodes/shift.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/resource.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/resource.h \
  arch/arm64/include/generated/uapi/asm/resource.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/resource.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/resource.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/latencytop.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/sched/prio.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/signal_types.h \
    $(wildcard include/config/old/sigaction.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/signal.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi/asm/signal.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/signal.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/signal.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/signal-defs.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/uapi/asm/siginfo.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/asm-generic/siginfo.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/mm_types_task.h \
    $(wildcard include/config/arch/want/batched/unmap/tlb/flush.h) \
    $(wildcard include/config/split/ptlock/cpus.h) \
    $(wildcard include/config/arch/enable/split/pmd/ptlock.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/mm_event.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/task_io_accounting.h \
    $(wildcard include/config/task/io/accounting.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/rseq.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/sched/task_stack.h \
    $(wildcard include/config/stack/growsup.h) \
    $(wildcard include/config/debug/stack/usage.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/magic.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/stat.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/kmod.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/umh.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/gfp.h \
    $(wildcard include/config/dmauser/pages.h) \
    $(wildcard include/config/zone/dma.h) \
    $(wildcard include/config/zone/dma32.h) \
    $(wildcard include/config/zone/device.h) \
    $(wildcard include/config/pm/sleep.h) \
    $(wildcard include/config/memory/isolation.h) \
    $(wildcard include/config/compaction.h) \
    $(wildcard include/config/cma.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/mmzone.h \
    $(wildcard include/config/force/max/zoneorder.h) \
    $(wildcard include/config/zsmalloc.h) \
    $(wildcard include/config/memory/hotplug.h) \
    $(wildcard include/config/flat/node/mem/map.h) \
    $(wildcard include/config/page/extension.h) \
    $(wildcard include/config/no/bootmem.h) \
    $(wildcard include/config/deferred/struct/page/init.h) \
    $(wildcard include/config/transparent/hugepage.h) \
    $(wildcard include/config/have/memory/present.h) \
    $(wildcard include/config/have/memoryless/nodes.h) \
    $(wildcard include/config/have/memblock/node/map.h) \
    $(wildcard include/config/need/multiple/nodes.h) \
    $(wildcard include/config/have/arch/early/pfn/to/nid.h) \
    $(wildcard include/config/sparsemem/extreme.h) \
    $(wildcard include/config/memory/hotremove.h) \
    $(wildcard include/config/holes/in/zone.h) \
    $(wildcard include/config/arch/has/holes/memorymodel.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/pageblock-flags.h \
    $(wildcard include/config/hugetlb/page.h) \
    $(wildcard include/config/hugetlb/page/size/variable.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/page-flags-layout.h \
  include/generated/bounds.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/sparsemem.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/memory_hotplug.h \
    $(wildcard include/config/arch/has/add/pages.h) \
    $(wildcard include/config/have/arch/nodedata/extension.h) \
    $(wildcard include/config/have/bootmem/info/node.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/notifier.h \
    $(wildcard include/config/tree/srcu.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rwsem.h \
    $(wildcard include/config/rwsem/spin/on/owner.h) \
    $(wildcard include/config/rwsem/generic/spinlock.h) \
    $(wildcard include/config/rwsem/prio/aware.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/err.h \
  arch/arm64/include/generated/asm/rwsem.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/rwsem.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/srcu.h \
    $(wildcard include/config/tiny/srcu.h) \
    $(wildcard include/config/srcu.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rcu_segcblist.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/srcutree.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rcu_node_tree.h \
    $(wildcard include/config/rcu/fanout.h) \
    $(wildcard include/config/rcu/fanout/leaf.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/completion.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/topology.h \
    $(wildcard include/config/use/percpu/numa/node/id.h) \
    $(wildcard include/config/sched/smt.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/topology.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/arch_topology.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/topology.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/sysctl.h \
    $(wildcard include/config/sysctl.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/sysctl.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/elf.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/elf.h \
    $(wildcard include/config/compat/vdso.h) \
  arch/arm64/include/generated/asm/user.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/user.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/elf.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/uapi/linux/elf-em.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/kobject.h \
    $(wildcard include/config/uevent/helper.h) \
    $(wildcard include/config/debug/kobject/release.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/sysfs.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/kernfs.h \
    $(wildcard include/config/kernfs.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/idr.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/radix-tree.h \
    $(wildcard include/config/radix/tree/multiorder.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/kobject_ns.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/kref.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/moduleparam.h \
    $(wildcard include/config/alpha.h) \
    $(wildcard include/config/ia64.h) \
    $(wildcard include/config/ppc64.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/rbtree_latch.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/error-injection.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/error-injection.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/tracepoint-defs.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/static_key.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/cfi.h \
    $(wildcard include/config/cfi/clang/shadow.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/arch/arm64/include/asm/module.h \
    $(wildcard include/config/arm64/module/plts.h) \
    $(wildcard include/config/dynamic/ftrace.h) \
    $(wildcard include/config/randomize/base.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/asm-generic/module.h \
    $(wildcard include/config/have/mod/arch/specific.h) \
    $(wildcard include/config/modules/use/elf/rel.h) \
    $(wildcard include/config/modules/use/elf/rela.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/build-salt.h \
    $(wildcard include/config/build/salt.h) \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/elfnote.h \
  /home/gilgamesh/main.syncthing/utulek/agent/.obj/kbuild/MuditaOS-K-Kernel-opensource-012d6612e288d8daeac38b5544303b14b9608959/include/linux/vermagic.h \
  include/generated/utsrelease.h \

/home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel/kclock.mod.o: $(deps_/home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel/kclock.mod.o)

$(deps_/home/gilgamesh/main.syncthing/utulek/agent/project/kompakt_personalization/kclock/kernel/kclock.mod.o):
