#ifndef KCLOCK_APPLABEL_H
#define KCLOCK_APPLABEL_H

#include <stddef.h>

/* Resolve the default-locale launcher label for an Android package.
 * Returns 1 on success, 0 on failure. */
int app_label_for_package(const char *pkg, char *out, size_t outsz);

#endif
