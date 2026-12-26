import { afterEach, expect, test, vi } from 'vitest'
import { formatDate } from './date'

afterEach(() => vi.unstubAllEnvs())

test.each([
  ['Asia/Kolkata', -330],
  ['UTC', 0],
  ['Pacific/Honolulu', 600],
  ['Pacific/Kiritimati', -840],
])('formats the same calendar day in %s', (timeZone, offset) => {
  vi.stubEnv('TZ', timeZone)
  expect(new Date(2026, 11, 26).getTimezoneOffset()).toBe(offset) // the zone took effect

  expect(formatDate('2026-12-26')).toBe('26/12/2026')
  expect(formatDate('2026-04-01')).toBe('01/04/2026')
})
