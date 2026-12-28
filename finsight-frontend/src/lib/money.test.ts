import { expect, test } from 'vitest'
import { formatPaise, formatPaiseShort, paiseToText, parsePaise } from './money'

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

test.each([
  [0, '₹0'],
  [85000, '₹850'],
  [5200000, '₹52K'],
  [13000000, '₹1.3L'],
  [12000000000, '₹12Cr'],
])('shortens %i paise to %s', (paise, expected) => {
  expect(formatPaiseShort(paise)).toBe(expected)
})

test.each([
  ['1250.50', 125050],
  ['1,25,000.5', 12500050],
  [' ₹ 1,250 ', 125000],
  ['1.15', 115],
  ['0.05', 5],
  ['7.', 700],
  ['-500', -50000],
  ['-₹1,250.50', -125050],
  ['-0', 0],
])('reads "%s" as %i paise', (text, expected) => {
  expect(parsePaise(text)).toBe(expected)
})

test.each(['', '-', 'abc', '1.234', '1.2.3', '--5', '1e5', '99999999999999999'])(
  'refuses "%s"',
  (text) => {
    expect(parsePaise(text)).toBeNull()
  },
)

test.each([125050, 5, 0, -125050, 100_000_000_000_000])('%i survives editing', (paise) => {
  expect(parsePaise(paiseToText(paise))).toBe(paise)
})
