#define _GNU_SOURCE
#include <errno.h>
#include <stdio.h>
#include <string.h>
#include <sys/mount.h>

static int fail(const char *what, const char *path) {
    fprintf(stderr, "nfcbind: %s %s: %s\n", what, path, strerror(errno));
    return 1;
}

int main(int argc, char **argv) {
    if (argc == 4 && strcmp(argv[1], "bind") == 0) {
        if (mount(argv[2], argv[3], NULL, MS_BIND, NULL) != 0)
            return fail("bind", argv[3]);
        return 0;
    }
    if (argc == 3 && strcmp(argv[1], "private") == 0) {
        if (mount(NULL, argv[2], NULL, MS_PRIVATE, NULL) != 0)
            return fail("private", argv[2]);
        return 0;
    }
    fprintf(stderr, "usage: nfcbind bind SRC DST | nfcbind private TARGET\n");
    return 2;
}
