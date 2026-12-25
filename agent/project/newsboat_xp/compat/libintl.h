#ifndef NEWSBOAT_WIN_LIBINTL_H_
#define NEWSBOAT_WIN_LIBINTL_H_
/* Windows builds ship without gettext; newsboat's messages are untranslated. */
#ifdef __cplusplus
extern "C" {
#endif
static inline char *gettext(const char *msg)
{
	return (char *)msg;
}
static inline char *ngettext(const char *msg1, const char *msg2, unsigned long n)
{
	return (char *)(n == 1 ? msg1 : msg2);
}
static inline char *bindtextdomain(const char *domain, const char *dir)
{
	(void)domain;
	(void)dir;
	return (char *)"";
}
static inline char *bind_textdomain_codeset(const char *domain, const char *codeset)
{
	(void)domain;
	(void)codeset;
	return (char *)"";
}
static inline char *textdomain(const char *domain)
{
	(void)domain;
	return (char *)"";
}
#ifdef __cplusplus
}
#endif
#endif
