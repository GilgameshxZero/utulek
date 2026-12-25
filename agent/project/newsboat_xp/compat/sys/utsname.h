#ifndef NEWSBOAT_WIN_UTSNAME_H_
#define NEWSBOAT_WIN_UTSNAME_H_
#ifdef __cplusplus
extern "C" {
#endif
struct utsname {
	char sysname[65];
	char nodename[65];
	char release[65];
	char version[65];
	char machine[65];
};
int uname(struct utsname *buf);
#ifdef __cplusplus
}
#endif
#endif
