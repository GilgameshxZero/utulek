#ifndef NEWSBOAT_WIN_GRP_H_
#define NEWSBOAT_WIN_GRP_H_
#include <sys/types.h>
#ifndef NEWSBOAT_WIN_UID_T
#define NEWSBOAT_WIN_UID_T
typedef unsigned int uid_t;
typedef unsigned int gid_t;
#endif
#ifdef __cplusplus
extern "C" {
#endif
struct group {
	char *gr_name;
	gid_t gr_gid;
};
struct group *getgrgid(gid_t gid);
#ifdef __cplusplus
}
#endif
#endif
