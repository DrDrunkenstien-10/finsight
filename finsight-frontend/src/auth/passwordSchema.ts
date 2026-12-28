import { z } from 'zod'

export const MIN_PASSWORD_LENGTH = 12

/** The backend's rule for new passwords (AUTH-2). BCrypt can't hash more than 72 bytes. */
export const newPasswordSchema = z
  .string()
  .min(MIN_PASSWORD_LENGTH, `Use at least ${MIN_PASSWORD_LENGTH} characters`)
  .refine(
    (password) => new TextEncoder().encode(password).length <= 72,
    'Use a shorter password (at most 72 English characters)',
  )
