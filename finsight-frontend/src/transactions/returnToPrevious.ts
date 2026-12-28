import { useLocation, useNavigate } from 'react-router'

/**
 * Router state for links to the add and edit pages. It tells them that the previous history entry
 * is a page of this app, which isn't so for a bookmark or after signing in again.
 */
export const returnState = { canGoBack: true }

/** Leaves the add or edit page for the one the user came from, with its filters. */
export function useReturnToPrevious() {
  const navigate = useNavigate()
  const { state } = useLocation()
  const canGoBack = (state as Partial<typeof returnState> | null)?.canGoBack
  return () => void (canGoBack ? navigate(-1) : navigate('/transactions', { replace: true }))
}
