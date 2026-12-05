# Provision users automatically with SCIM

Updated: 2026-12-04 for Telemetra v0.1.0. For tenant administrators.

User provisioning lets your identity provider create, update and deactivate
Telemetra users for you, using the SCIM 2.0 standard. When someone joins, changes
name or leaves in your directory, Telemetra follows.

## How it works

- You choose **one customer** whose users your identity provider manages. New
  accounts are created under that customer with customer-user permissions.
- Telemetra never takes over an existing account by matching its email address.
- Deactivating a user in your provider disables their Telemetra account. Deleting
  them in your provider also keeps a disabled Telemetra account, so history and
  audit records remain intact.
- [Single sign-on](single-sign-on.md) links are managed separately.

## Set up provisioning

1. Create the customer whose users will be provisioned, if it doesn't exist yet.
2. Open **Enterprise → User provisioning**.
3. Under **Provisioning access**, choose the **Customer** and click **Save settings**.
   The customer can't be changed after this first save.
4. Click **Issue new token** and copy the token right away. It's shown only once.
5. In your identity provider's SCIM settings, enter:
   - the **SCIM endpoint** shown on the page (it ends in `/scim/v2`), and
   - the token, using bearer-token authentication.
6. Back in Telemetra, select **Enable provisioning** and click **Save settings**.

![The user provisioning page with provisioning access settings and the SCIM endpoint](images/user-provisioning.png)

Provisioned users appear under **Customers →** *your customer* **→ Users**.

## What your provider sends

| SCIM attribute | Used for |
| --- | --- |
| `userName` | The user's email address (required) |
| `externalId` | A stable ID from your directory |
| `name.givenName`, `name.familyName` | First and last name |
| `active` | `false` disables the account, `true` enables it again |

Groups and role synchronization are not available in this version.

## Manage the token

- Tokens expire after 90 days. The page shows the expiry date.
- **Issue new token** replaces the current token immediately. Update your provider
  with the new one.
- **Revoke token** stops your provider's access at once. It doesn't change whether
  existing users are active or disabled.

## Troubleshooting

| Problem | What to do |
| --- | --- |
| Your provider gets `401 Unauthorized` | The token expired, was replaced or was revoked. Issue a new token and update your provider. |
| Your provider can't reach the endpoint | Production deployments require HTTPS. Check the endpoint address with your deployment operator. |
| A user wasn't created because the email already exists | Existing accounts are never adopted. Remove or rename the existing account, or keep managing that person manually. |
| You need to provision a different customer | The customer is fixed after the first save. Ask your deployment operator for help. |

Microsoft Entra ID and Okta connectors have not been validated yet.
