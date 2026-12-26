// Applies the theme before first paint. It is a separate file rather than an
// inline script so that a strict Content-Security-Policy works.
// Keep in step with src/lib/theme.ts.
;(function () {
  var theme = localStorage.getItem('finsight-theme')
  var dark =
    theme === 'dark' || (theme !== 'light' && matchMedia('(prefers-color-scheme: dark)').matches)
  document.documentElement.classList.toggle('dark', dark)
})()
