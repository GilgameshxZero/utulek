#ifndef NEWSBOAT_WIN_GLOB_H_
#define NEWSBOAT_WIN_GLOB_H_
#include <stddef.h>
#define GLOB_ERR 1
typedef struct {
	size_t gl_pathc;
	char **gl_pathv;
} glob_t;
#ifdef __cplusplus
extern "C" {
#endif
int glob(const char *pattern, int flags, int (*errfunc)(const char *, int), glob_t *pglob);
void globfree(glob_t *pglob);
#ifdef __cplusplus
}
#endif
#endif
