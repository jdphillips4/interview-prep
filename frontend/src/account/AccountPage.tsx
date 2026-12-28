import { useMutation } from '@tanstack/react-query'
import { deleteAccount } from '../api/auth'
import { useCurrentUser, useForgetUser } from '../auth/currentUser'
import { ConfirmButton } from '../components/ConfirmButton'
import { errorMessage } from '../components/errors'

export function AccountPage() {
  const { data: user } = useCurrentUser()
  const forgetUser = useForgetUser()
  const deletion = useMutation({ mutationFn: deleteAccount, onSuccess: forgetUser })

  return (
    <section>
      <h2>Account</h2>
      <p>Logged in as {user?.email}.</p>
      <h3>Delete account</h3>
      <p>This permanently deletes your account, your resume, and all your saved jobs.</p>
      {deletion.isError && <p role="alert">{errorMessage(deletion.error)}</p>}
      <ConfirmButton
        label="Delete account"
        question="Delete everything? This can't be undone."
        confirmLabel="Yes, delete my account"
        onConfirm={() => deletion.mutate()}
        disabled={deletion.isPending}
      />
    </section>
  )
}
