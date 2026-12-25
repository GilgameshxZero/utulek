#ifndef NEWSBOAT_WIN_LANGINFO_H_
#define NEWSBOAT_WIN_LANGINFO_H_
#define CODESET 0
static inline char *nl_langinfo(int item)
{
	(void)item;
	return (char *)"UTF-8";
}
#endif
