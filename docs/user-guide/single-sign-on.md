# Sign in with your organization's identity provider

Updated: 2026-12-04 for Telemetra v0.1.0. For tenant administrators, with a short
section for users.

Single sign-on (SSO) lets your users sign in to Telemetra with their work account
from an OpenID Connect identity provider such as Keycloak. Your identity provider
handles the sign-in, including its MFA policy. Telemetra keeps each user's
existing permissions.

## How it works

- Your deployment operator approves the identity providers your tenant can use.
  You choose one and enter your application's details.
- SSO works only for Telemetra users you **explicitly link** to an identity in
  your provider. Telemetra links accounts by the provider's immutable subject ID,
  never by matching email addresses.
- Password login always stays available, for recovery.

## Connect your identity provider

1. Open **Enterprise → Single sign-on**.
2. Under **Identity provider connection**:
   - **Approved identity provider**: choose your provider. Its issuer address is shown.
   - **Client ID**: the client ID of the application you registered in your provider.
   - **Replacement client secret (optional)**: enter the secret when you first
     connect or when you rotate it. Leave it empty to keep the saved secret.
     Saved secrets are never shown again.
   - **Sign-in label**: the text on the sign-in button, for example "Sign in with Contoso".
3. Copy the **Identity provider callback URL** and register it as a redirect URI
   for your application in the identity provider.
4. Select **Enable single sign-on** and click **Save connection**.

![The single sign-on settings page with the provider connection, sign-in URLs and linked identities](images/sso-settings.png)

The page shows your **Organization sign-in URL**. Use **Test sign-in in a new tab**
to try it. A private browser window keeps your current session out of the way.

## Link users

Each person who signs in with SSO needs a Telemetra account and a link to their
identity.

1. Create the Telemetra user first, as usual.
2. In your identity provider, find the user's **subject ID** (the `sub` claim).
3. Under **Linked identities**, search for the user by email, choose them under
   **Existing Telemetra user**, enter the **Identity provider subject ID**, and
   click **Link identity**.

To stop someone using SSO, click **Remove** next to their link. Their password
login is unaffected.

## For users: sign in with your work account

Use your organization's sign-in URL, or your tenant's
[branded login page](branding.md#publish-a-branded-login-page), and click the
work-account button.

![The identity provider's sign-in page reached from Telemetra](images/sso-identity-provider.png)

After you sign in with your identity provider, you arrive in your usual Telemetra
workspace with your usual permissions.

## Turn SSO off

Clear **Enable single sign-on** and click **Save connection**. New SSO sign-ins are
refused, including for linked users, and the button disappears from your branded
login page. Password login keeps working. Sessions that are already signed in
continue until they expire, because disabling SSO does not sign anyone out.

**Delete connection** removes the connection entirely.

## Troubleshooting

| Problem | What to do |
| --- | --- |
| A user sees a generic login error after signing in at the provider | Their identity isn't linked, or it's linked with a different subject ID. Matching email addresses alone are not enough. Check **Linked identities**. |
| The provider reports an invalid redirect URI | Register the exact **Identity provider callback URL** in your provider. |
| Your provider isn't in the list | Ask your deployment operator to approve it. |
| The SSO button doesn't appear on the login page | Check that SSO is enabled and saved, and that you're on your tenant's branded login page. |

Not available in this version: SAML, requiring SSO for everyone, mapping roles from
the identity provider, and signing out of the identity provider when you sign out
of Telemetra.
