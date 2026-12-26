const inr = new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })

/** Formats integer paise as rupees: `125050` becomes `₹1,250.50`. */
export function formatPaise(paise: number): string {
  return inr.format(paise / 100)
}
