import { SlidersHorizontalIcon } from 'lucide-react'
import { useEffect, useEffectEvent, useId, useState } from 'react'
import { useAccounts } from '@/accounts/accountQueries'
import { useCategories } from '@/categories/categoryQueries'
import { FormField } from '@/components/FormField'
import { SelectField } from '@/components/SelectField'
import { Button } from '@/components/ui/button'
import { NativeSelectOptGroup, NativeSelectOption } from '@/components/ui/native-select'
import { type Filter, panelFilters } from './filterNames'

const SEARCH_DELAY_MS = 300

export function TransactionFilters({
  params,
  onChange,
  onClear,
}: {
  params: URLSearchParams
  /** An empty value removes the filter. */
  onChange: (filter: Filter, value: string) => void
  onClear: () => void
}) {
  const panelId = useId()
  const activeCount = panelFilters.filter((name) => params.get(name)).length
  const [open, setOpen] = useState(activeCount > 0)
  const { data: accounts = [] } = useAccounts()
  const { data: categories = [] } = useCategories()

  const bind = (name: Filter) => ({
    value: params.get(name) ?? '',
    onChange: (event: { target: { value: string } }) => onChange(name, event.target.value),
  })
  const categoryOptions = (kind: string) =>
    categories
      .filter((category) => category.kind === kind)
      .map((category) => (
        <NativeSelectOption key={category.id} value={category.id}>
          {category.name}
        </NativeSelectOption>
      ))

  return (
    <search className="mb-4 grid gap-4">
      <div className="flex items-end gap-2">
        <SearchField query={params.get('q') ?? ''} onSearch={(text) => onChange('q', text)} />
        <Button
          variant="outline"
          className="h-11 md:h-10"
          aria-expanded={open}
          aria-controls={panelId}
          onClick={() => setOpen(!open)}
        >
          <SlidersHorizontalIcon aria-hidden />
          {activeCount > 0 ? `Filters (${activeCount})` : 'Filters'}
        </Button>
      </div>
      <div id={panelId} hidden={!open}>
        <div className="grid gap-4 rounded-xl border p-4 min-[28rem]:grid-cols-2 lg:grid-cols-5">
          <FormField label="From" type="date" {...bind('from')} />
          <FormField label="To" type="date" {...bind('to')} />
          <SelectField label="Type" {...bind('type')}>
            <NativeSelectOption value="">All types</NativeSelectOption>
            <NativeSelectOption value="EXPENSE">Expense</NativeSelectOption>
            <NativeSelectOption value="INCOME">Income</NativeSelectOption>
            <NativeSelectOption value="TRANSFER">Transfer</NativeSelectOption>
          </SelectField>
          <SelectField label="Account" {...bind('accountId')}>
            <NativeSelectOption value="">All accounts</NativeSelectOption>
            {accounts.map(({ id, name, archived }) => (
              <NativeSelectOption key={id} value={id}>
                {archived ? `${name} (archived)` : name}
              </NativeSelectOption>
            ))}
          </SelectField>
          <SelectField label="Category" {...bind('categoryId')}>
            <NativeSelectOption value="">All categories</NativeSelectOption>
            <NativeSelectOptGroup label="Expense">
              {categoryOptions('EXPENSE')}
            </NativeSelectOptGroup>
            <NativeSelectOptGroup label="Income">{categoryOptions('INCOME')}</NativeSelectOptGroup>
          </SelectField>
        </div>
      </div>
      {(activeCount > 0 || params.get('q')) && (
        <Button variant="ghost" className="h-11 justify-self-start md:h-9" onClick={onClear}>
          Clear filters
        </Button>
      )}
    </search>
  )
}

/** Searches a moment after the user stops typing. */
function SearchField({ query, onSearch }: { query: string; onSearch: (text: string) => void }) {
  const [text, setText] = useState(query)
  const [shownQuery, setShownQuery] = useState(query)

  // Follows changes from elsewhere, such as Clear filters or the Back button.
  if (query !== shownQuery) {
    setShownQuery(query)
    if (text.trim() !== query) setText(query)
  }

  const search = useEffectEvent(onSearch)
  useEffect(() => {
    const trimmed = text.trim()
    if (trimmed === query) return
    const timer = setTimeout(() => search(trimmed), SEARCH_DELAY_MS)
    return () => clearTimeout(timer)
  }, [text, query])

  return (
    <FormField
      label="Search"
      type="search"
      placeholder="Description or note"
      autoComplete="off"
      value={text}
      onChange={(event) => setText(event.target.value)}
    />
  )
}
