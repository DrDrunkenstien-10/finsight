/** The URL parameters that the panel edits. The search text has its own field. */
export const panelFilters = ['from', 'to', 'type', 'accountId', 'categoryId'] as const
export type Filter = (typeof panelFilters)[number] | 'q'

export const filterNames: readonly Filter[] = [...panelFilters, 'q']
