/** ₹1 lakh crore, the backend's limit for an amount or opening balance. */
export const MAX_PAISE = 100_000_000_000_000

const inr = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })

/** Formats integer paise as rupees: `125050` becomes `₹1,250.50`. */
export function formatPaise(paise: number): string {
  return inr.format(paise / 100)
}

const shortInr = new Intl.NumberFormat('en-IN', {
  style: 'currency',
  currency: 'INR',
  notation: 'compact',
  minimumFractionDigits: 0,
  maximumFractionDigits: 1,
})

/** Rounds paise to a short amount for a chart axis: `13000000` becomes `₹1.3L`. */
export function formatPaiseShort(paise: number): string {
  return shortInr.format(paise / 100)
}

/** Reads rupees as typed, such as `1,25,000.50` or `-500`, into integer paise. Null if that isn't possible. */
export function parsePaise(text: string): number | null {
  const match = /^(-?)₹?(\d+)(?:\.(\d{0,2}))?$/.exec(text.replace(/[\s,]/g, ''))
  if (!match) return null
  const [, sign, rupees, fraction = ''] = match
  // Joins the digits instead of multiplying by 100, which isn't exact: 1.15 * 100 is 114.99999999999999.
  const paise = Number(rupees + fraction.padEnd(2, '0'))
  if (!Number.isSafeInteger(paise)) return null
  return sign && paise ? -paise : paise
}

/** The text for editing an amount: `125050` becomes `1250.50`. */
export function paiseToText(paise: number): string {
  return (paise / 100).toFixed(2)
}
