import { afterEach, beforeEach, expect, test, vi } from 'vitest'
import { readPeriod } from './period'

beforeEach(() => void vi.useFakeTimers())
afterEach(() => void vi.useRealTimers())

function periodAt(today: string, query: string) {
  vi.setSystemTime(new Date(`${today}T12:00:00`))
  return readPeriod(new URLSearchParams(query))
}

test.each([
  ['2026-12-28', '', 'this-month', '2026-12-01', '2026-12-31'],
  ['2028-02-10', '', 'this-month', '2028-02-01', '2028-02-29'],
  ['2026-12-31', 'period=last-month', 'last-month', '2026-11-01', '2026-11-30'],
  ['2027-01-31', 'period=last-month', 'last-month', '2026-12-01', '2026-12-31'],
  ['2026-12-28', 'period=month&month=2026-02', 'month', '2026-02-01', '2026-02-28'],
  ['2027-03-31', 'period=this-year', 'this-year', '2026-04-01', '2027-03-31'],
  ['2027-04-01', 'period=this-year', 'this-year', '2027-04-01', '2028-03-31'],
  [
    '2026-12-28',
    'period=custom&from=2026-01-05&to=2026-01-05',
    'custom',
    '2026-01-05',
    '2026-01-05',
  ],
])('on %s, "%s" is %s from %s to %s', (today, query, kind, from, to) => {
  expect(periodAt(today, query)).toEqual({ kind, range: { from, to } })
})

test.each(['period=nope', 'period=month', 'period=month&month=2026-13', 'period=month&month=2026'])(
  '"%s" falls back to this month',
  (query) => {
    expect(periodAt('2026-12-28', query)).toEqual({
      kind: 'this-month',
      range: { from: '2026-12-01', to: '2026-12-31' },
    })
  },
)

test.each([
  'period=custom',
  'period=custom&from=2026-01-05',
  'period=custom&from=2026-01-05&to=2026-01-04',
  'period=custom&from=2026-02-30&to=2026-03-04',
])('"%s" has no range yet', (query) => {
  expect(periodAt('2026-12-28', query)).toEqual({ kind: 'custom', range: null })
})
