#ifndef NEWSBOAT_WIN_PWD_H_
#define NEWSBOAT_WIN_PWD_H_
#include <sys/types.h>
#ifndef NEWSBOAT_WIN_UID_T
#define NEWSBOAT_WIN_UID_T
typedef unsigned int uid_t;
typedef unsigned int gid_t;
#endif
#ifdef __cplusplus
extern "C" {
#endif
struct passwd {
	char *pw_name;
	char *pw_dir;
	uid_t pw_uid;
	gid_t pw_gid;
};
struct passwd *getpwuid(uid_t uid);
uid_t getuid(void);
#ifdef __cplusplus
}
#endif
#endif
