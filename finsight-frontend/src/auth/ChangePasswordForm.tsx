import { zodResolver } from '@hookform/resolvers/zod'
import { useForm, useWatch } from 'react-hook-form'
import { toast } from 'sonner'
import { z } from 'zod'
import { FormError } from '@/components/FormError'
import { FormField } from '@/components/FormField'
import { SubmitButton } from '@/components/SubmitButton'
import { FieldGroup } from '@/components/ui/field'
import { showServerErrors } from '@/lib/formErrors'
import { useAuthStatus, useChangePassword } from './authQueries'
import { PasswordLength } from './PasswordLength'
import { newPasswordSchema } from './passwordSchema'

const schema = z
  .object({
    currentPassword: z.string().min(1, 'Enter your current password'),
    newPassword: newPasswordSchema,
    repeatPassword: z.string(),
  })
  .refine((values) => values.newPassword === values.repeatPassword, {
    path: ['repeatPassword'],
    message: "The passwords don't match",
  })

export function ChangePasswordForm() {
  const { data: status } = useAuthStatus()
  const changePassword = useChangePassword()
  const { control, register, handleSubmit, reset, setError, formState } = useForm({
    resolver: zodResolver(schema),
    mode: 'onTouched',
    defaultValues: { currentPassword: '', newPassword: '', repeatPassword: '' },
  })
  const { errors, isSubmitting } = formState
  const password = useWatch({ control, name: 'newPassword' })

  const onSubmit = handleSubmit(async ({ currentPassword, newPassword }) => {
    try {
      await changePassword.mutateAsync({ currentPassword, newPassword })
    } catch (error) {
      showServerErrors(error, setError, {
        currentPassword: 'Current password',
        newPassword: 'New password',
      })
      return
    }
    reset()
    toast.success('Password changed. Your other devices are signed out.')
  })

  return (
    <form noValidate onSubmit={(event) => void onSubmit(event)}>
      <FieldGroup>
        {/* Tells password managers which login to update. */}
        <input
          type="text"
          name="username"
          autoComplete="username"
          value={status?.username ?? ''}
          readOnly
          hidden
        />
        <FormField
          label="Current password"
          type="password"
          autoComplete="current-password"
          error={errors.currentPassword?.message}
          {...register('currentPassword')}
        />
        <FormField
          label="New password"
          type="password"

          autoComplete="new-password"
          error={errors.newPassword?.message}
          {...register('newPassword')}
        >
          <PasswordLength password={password} />
        </FormField>
        <FormField
          label="Repeat new password"
          type="password"
          autoComplete="new-password"
          error={errors.repeatPassword?.message}
          {...register('repeatPassword')}
        />
        <FormError message={errors.root?.message} />
        <SubmitButton pending={isSubmitting} className="self-start px-4">
          {isSubmitting ? 'Changing…' : 'Change password'}
        </SubmitButton>
      </FieldGroup>
    </form>
  )
}
