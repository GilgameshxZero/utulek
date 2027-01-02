/* Shared userspace/kernel interface for the kclock module. */
#ifndef KCLOCK_IOCTL_H
#define KCLOCK_IOCTL_H

#define KCLOCK_IMG_W 480
#define KCLOCK_IMG_H 800
#define KCLOCK_IMG_SIZE (KCLOCK_IMG_W * KCLOCK_IMG_H * 4)

#define KCLOCK_IOC_MAGIC 'K'
#define KCLOCK_IOC_REFRESH _IO(KCLOCK_IOC_MAGIC, 0)
#define KCLOCK_IOC_GET_STATE _IO(KCLOCK_IOC_MAGIC, 1)
#define KCLOCK_IOC_REFRESH_CLEAR _IO(KCLOCK_IOC_MAGIC, 2)

#endif
