/** For example "1 transaction" or "1,20,000 transactions". */
export function transactionCount(count: number): string {
  return `${count.toLocaleString('en-IN')} ${count === 1 ? 'transaction' : 'transactions'}`
}
