/** Lets the browser save a file under a name. */
export function saveFile(content: Blob, name: string) {
  const url = URL.createObjectURL(content)
  const link = document.createElement('a')
  link.href = url
  link.download = name
  link.click()
  // Not at once, because some browsers start the download later.
  setTimeout(() => URL.revokeObjectURL(url), 60_000)
}
