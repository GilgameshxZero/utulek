#ifndef NEWSBOAT_WIN_POSIX_H_
#define NEWSBOAT_WIN_POSIX_H_
#ifdef _WIN32
#include <sys/types.h>
#ifndef NEWSBOAT_WIN_UID_T
#define NEWSBOAT_WIN_UID_T
typedef unsigned int uid_t;
typedef unsigned int gid_t;
#endif
#include <sys/stat.h>
#include <wchar.h>
#ifndef _POSIX_PATH_MAX
#define _POSIX_PATH_MAX 260
#endif
#ifndef S_IFLNK
#define S_IFLNK 0xA000
#endif
#ifndef S_IFSOCK
#define S_IFSOCK 0xC000
#endif
#ifndef S_IFREG
#define S_IFREG 0x8000
#endif
#include <io.h>
#include <direct.h>
#ifdef DELETE
#undef DELETE
#endif
#ifdef __cplusplus
extern "C" {
#endif
char *nb_strptime(const char *s, const char *format, struct tm *tm);
unsigned int nb_sleep(unsigned int seconds);
int nb_lstat(const char *path, struct stat *buf);
int nb_mkstemp(char *name_template);
char *nb_strcasestr(const char *haystack, const char *needle);
char *getpass(const char *prompt);
#ifdef __cplusplus
}
#endif
#define strptime nb_strptime
#define sleep nb_sleep
#define lstat(path, buf) nb_lstat((path), (buf))
#define mkstemp(template) nb_mkstemp(template)
#define unlink(path) _unlink(path)
#define chdir(path) _chdir(path)
#define mkdir(path, mode) _mkdir(path)
#define strcasestr(haystack, needle) nb_strcasestr((haystack), (needle))
#endif
#endif
