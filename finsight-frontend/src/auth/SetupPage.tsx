import { zodResolver } from '@hookform/resolvers/zod'
import { useForm, useWatch } from 'react-hook-form'
import { z } from 'zod'
import { FormError } from '@/components/FormError'
import { FormField } from '@/components/FormField'
import { SubmitButton } from '@/components/SubmitButton'
import { FieldGroup } from '@/components/ui/field'
import { showServerErrors } from '@/lib/formErrors'
import { AuthLayout } from './AuthLayout'
import { useSetUp } from './authQueries'
import { PasswordLength } from './PasswordLength'
import { newPasswordSchema } from './passwordSchema'

const schema = z
  .object({
    setupCode: z.string().trim().min(1, 'Enter the setup code'),
    username: z
      .string()
      .trim()
      .min(3, 'Use at least 3 characters')
      .max(50, 'Use at most 50 characters'),
    password: newPasswordSchema,
    repeatPassword: z.string(),
  })
  .refine((values) => values.password === values.repeatPassword, {
    path: ['repeatPassword'],
    message: "The passwords don't match",
  })

/** First run only: creates the single user. `AuthGate` leaves this page once that succeeds. */
export function SetupPage() {
  const setUp = useSetUp()
  const { control, register, handleSubmit, setError, formState } = useForm({
    resolver: zodResolver(schema),
    mode: 'onTouched',
    defaultValues: { setupCode: '', username: '', password: '', repeatPassword: '' },
  })
  const { errors, isSubmitting } = formState
  const password = useWatch({ control, name: 'password' })

  const onSubmit = handleSubmit(({ setupCode, username, password }) =>
    setUp.mutateAsync({ setupCode, username, password }).catch((error: unknown) =>
      showServerErrors(error, setError, {
        setupCode: 'Setup code',
        username: 'Username',
        password: 'Password',
      }),
    ),
  )

  return (
    <AuthLayout title="Set up Finsight" description="Create the login for this install.">
      <form noValidate onSubmit={(event) => void onSubmit(event)}>
        <FieldGroup>
          <FormField
            label="Setup code"
            hint="Find it in the server's log, on the line that starts with “Setup code”."
            autoComplete="off"
            autoCapitalize="characters"
            spellCheck={false}
            autoFocus
            error={errors.setupCode?.message}
            {...register('setupCode')}
          />
          <FormField
            label="Username"
            autoComplete="username"
            autoCapitalize="none"
            error={errors.username?.message}
            {...register('username')}
          />
          <FormField
            label="Password"
            type="password"

            autoComplete="new-password"
            error={errors.password?.message}
            {...register('password')}
          >
            <PasswordLength password={password} />
          </FormField>
          <FormField
            label="Repeat password"
            type="password"
            autoComplete="new-password"
            error={errors.repeatPassword?.message}
            {...register('repeatPassword')}
          />
          <FormError message={errors.root?.message} />
          <SubmitButton pending={isSubmitting}>
            {isSubmitting ? 'Creating…' : 'Create user'}
          </SubmitButton>
        </FieldGroup>
      </form>
    </AuthLayout>
  )
}
