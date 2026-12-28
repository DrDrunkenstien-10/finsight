import { PencilIcon, PlusIcon, Trash2Icon } from 'lucide-react'
import { type RefObject, useRef } from 'react'
import { toast } from 'sonner'
import { FormError } from '@/components/FormError'
import { Button } from '@/components/ui/button'
import { Card, CardAction, CardContent, CardHeader, CardTitle } from '@/components/ui/card'
import { Spinner } from '@/components/ui/spinner'
import {
  type Category,
  type CategoryKind,
  useCategories,
  useCreateCategory,
  useRenameCategory,
} from './categoryQueries'
import { CategoryNameDialog } from './CategoryNameDialog'
import { DeleteCategoryDialog } from './DeleteCategoryDialog'
import { transactionCount } from './transactionCount'

export function CategoriesPage() {
  const { data: categories, isPending, isFetching, refetch } = useCategories()

  return (
    <>
      <title>Categories · Finsight</title>
      <h1 className="mb-6 text-2xl font-semibold tracking-tight">Categories</h1>
      {categories ? (
        <div className="grid items-start gap-6 lg:grid-cols-2">
          <CategorySection kind="EXPENSE" title="Expense" categories={categories} />
          <CategorySection kind="INCOME" title="Income" categories={categories} />
        </div>
      ) : isPending ? (
        <Spinner className="size-6" />
      ) : (
        <div className="grid max-w-lg justify-items-start gap-4">
          <FormError message="Couldn't load your categories." />
          <Button variant="outline" disabled={isFetching} onClick={() => void refetch()}>
            Try again
          </Button>
        </div>
      )}
    </>
  )
}

function CategorySection({
  kind,
  title,
  categories,
}: {
  kind: CategoryKind
  title: string
  categories: Category[]
}) {
  const headingRef = useRef<HTMLHeadingElement>(null)
  const createCategory = useCreateCategory()
  const ofKind = categories.filter((category) => category.kind === kind)

  return (
    <Card>
      <CardHeader>
        <CardTitle className="row-span-2 self-center">
          <h2 ref={headingRef} tabIndex={-1} className="outline-none">
            {title}
          </h2>
        </CardTitle>
        <CardAction>
          <CategoryNameDialog
            title={`Add ${title.toLowerCase()} category`}
            submitLabel="Add category"
            trigger={
              <Button
                variant="outline"
                className="h-11 md:h-9"
                aria-label={`Add ${title.toLowerCase()} category`}
              >
                <PlusIcon aria-hidden />
                Add
              </Button>
            }
            onSave={async (name) => {
              await createCategory.mutateAsync({ name, kind })
              toast.success('Category added')
            }}
          />
        </CardAction>
      </CardHeader>
      <CardContent>
        <ul aria-label={`${title} categories`} className="divide-y">
          {ofKind.map((category) => (
            <CategoryRow
              key={category.id}
              category={category}
              targets={ofKind.filter((other) => other !== category)}
              headingRef={headingRef}
            />
          ))}
        </ul>
      </CardContent>
    </Card>
  )
}

function CategoryRow({
  category,
  targets,
  headingRef,
}: {
  category: Category
  targets: Category[]
  headingRef: RefObject<HTMLHeadingElement | null>
}) {
  const renameCategory = useRenameCategory(category.id)

  return (
    <li className="flex min-h-12 items-center gap-1 py-0.5">
      <div className="min-w-0 flex-1">
        <p className="wrap-anywhere">{category.name}</p>
        {category.transactionCount > 0 && (
          <p className="text-xs text-muted-foreground">
            {transactionCount(category.transactionCount)}
          </p>
        )}
      </div>
      {!category.system && (
        <>
          <CategoryNameDialog
            title={`Rename “${category.name}”`}
            submitLabel="Rename"
            initialName={category.name}
            trigger={<RowButton label={`Rename ${category.name}`} icon={PencilIcon} />}
            onSave={async (name) => {
              await renameCategory.mutateAsync({ name })
              toast.success('Category renamed')
            }}
          />
          <DeleteCategoryDialog
            category={category}
            targets={targets}
            trigger={<RowButton label={`Delete ${category.name}`} icon={Trash2Icon} />}
            focusAfterDelete={headingRef}
          />
        </>
      )}
    </li>
  )
}

function RowButton({
  label,
  icon: Icon,
  ...props
}: { label: string; icon: typeof PencilIcon } & React.ComponentProps<typeof Button>) {
  return (
    <Button
      variant="ghost"
      size="icon"
      aria-label={label}
      title={label}
      className="size-11 text-muted-foreground md:size-9"
      {...props}
    >
      <Icon aria-hidden />
    </Button>
  )
}
