import { zodResolver } from '@hookform/resolvers/zod'
import { Controller, useForm } from 'react-hook-form'
import { z } from 'zod'
import { FormError } from '@/components/FormError'
import { FormField } from '@/components/FormField'
import { SubmitButton } from '@/components/SubmitButton'
import { Field, FieldGroup, FieldLabel } from '@/components/ui/field'
import { Checkbox } from '@/components/ui/checkbox'
import { showServerErrors } from '@/lib/formErrors'
import { AuthLayout } from './AuthLayout'
import { useLogIn } from './authQueries'

const schema = z.object({
  username: z.string().trim().min(1, 'Enter your username'),
  password: z.string().min(1, 'Enter your password'),
  rememberMe: z.boolean(),
})

/** `AuthGate` leaves this page once the sign-in succeeds. */
export function LoginPage() {
  const logIn = useLogIn()
  const { control, register, handleSubmit, setError, setFocus, formState } = useForm({
    resolver: zodResolver(schema),
    defaultValues: { username: '', password: '', rememberMe: false },
  })
  const { errors, isSubmitting } = formState

  const onSubmit = handleSubmit((values) =>
    logIn.mutateAsync(values).catch((error: unknown) => {
      showServerErrors(error, setError, { username: 'Username', password: 'Password' })
      // Ready to type over, since the password is the likely mistake.
      setFocus('password', { shouldSelect: true })
    }),
  )

  return (
    <AuthLayout title="Sign in" description="Enter your details to see your finances.">
      <form noValidate onSubmit={(event) => void onSubmit(event)}>
        <FieldGroup>
          <FormField
            label="Username"
            autoComplete="username"
            autoCapitalize="none"
            autoFocus
            error={errors.username?.message}
            {...register('username')}
          />
          <FormField
            label="Password"
            type="password"
            autoComplete="current-password"
            error={errors.password?.message}
            {...register('password')}
          />
          <Controller
            control={control}
            name="rememberMe"
            render={({ field }) => (
              <Field orientation="horizontal">
                <Checkbox
                  id="remember-me"
                  ref={field.ref}
                  checked={field.value}
                  onCheckedChange={field.onChange}
                  onBlur={field.onBlur}
                />
                <FieldLabel htmlFor="remember-me" className="font-normal">
                  Remember me for 30 days
                </FieldLabel>
              </Field>
            )}
          />
          <FormError message={errors.root?.message} />
          <SubmitButton pending={isSubmitting}>
            {isSubmitting ? 'Signing in…' : 'Sign in'}
          </SubmitButton>
        </FieldGroup>
      </form>
    </AuthLayout>
  )
}
