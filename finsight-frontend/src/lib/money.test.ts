import { expect, test } from 'vitest'
import { formatPaise } from './money'

test.each([
  [125050, '₹1,250.50'],
  [11550000, '₹1,15,500.00'],
  [1234567890, '₹1,23,45,678.90'],
  [5, '₹0.05'],
  [0, '₹0.00'],
  [-125050, '-₹1,250.50'],
])('formats %i paise as %s', (paise, expected) => {
  expect(formatPaise(paise)).toBe(expected)
})
