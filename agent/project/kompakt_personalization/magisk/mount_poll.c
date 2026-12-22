#include <errno.h>
#include <fcntl.h>
#include <poll.h>
#include <stdlib.h>
#include <unistd.h>

int main(int argc, char **argv) {
    int timeout_ms = 300000;
    if (argc > 1) {
        int s = atoi(argv[1]);
        if (s > 0) timeout_ms = s * 1000;
    }

    int fd = open("/proc/self/mountinfo", O_RDONLY | O_CLOEXEC);
    if (fd < 0)
        return 2;

    struct pollfd pfd;
    pfd.fd = fd;
    pfd.events = POLLPRI;
    pfd.revents = 0;

    int rc;
    do {
        rc = poll(&pfd, 1, timeout_ms);
    } while (rc < 0 && errno == EINTR);

    close(fd);

    if (rc > 0 && (pfd.revents & (POLLPRI | POLLERR)))
        return 0;
    if (rc == 0)
        return 1;
    return 2;
}
