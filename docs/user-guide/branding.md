# Brand your workspace and login page

Updated: 2026-12-04 for Telemetra v0.1.0. For tenant administrators.

Give your tenant's workspace your organization's name, logo and navigation color,
and optionally publish a login page with the same brand that you can share with
your users.

| Default login | Your branded login |
| --- | --- |
| ![Default Telemetra login page](images/login-default.png) | ![A tenant's branded login page with its name, color and work-account sign-in option](images/login-branded.png) |

## What changes, and for whom

- **Signed-in users of your tenant** (administrators and customer users) see your
  organization name in the navigation bar and browser title, your logo, and your
  navigation color.
- **Your published login page**, if you publish one, shows the saved name, logo
  and color to anyone who opens its address.
- **Account emails** to your tenant's users use your name and color. See
  [Branded account emails](#branded-account-emails).
- **Not affected:** system administration, public dashboards, the default
  `/login` page, and dashboard designs, which keep their own colors. Other
  tenants never see your brand.

![A branded workspace showing the organization name and navigation color](images/workspace-branded.png)

Light colors work too. Telemetra picks black or white text and icons, whichever
is more readable on your color:

![A workspace with a white navigation bar and dark text](images/workspace-branded-light.png)

## Set your brand

1. Open **Enterprise → Tenant branding**.
2. Under **Brand details**, enter the **Organization name** and a **Primary color**
   as `#RRGGBB`, for example `#125f70`. Leave either blank to use the deployment
   default.
3. Under **Organization logo**, choose a PNG or JPEG file.
4. Check the **Live preview** on the right. Only you can see unsaved edits.
5. Click **Save branding**. To discard your edits, click **Cancel**.

![The tenant branding editor with brand details, live preview, deployment defaults and branded login page sections](images/branding-editor.png)

Other users pick up the change the next time they sign in or reload the page.

### Logo requirements

- PNG or JPEG only. SVG files and image links are not accepted.
- At most 512 KiB, and at most 2048 × 2048 pixels.
- Wide and tall logos are scaled to fit the navigation bar.

If a file is rejected, your previously saved logo and your other edits stay as
they were.

### Go back to the default brand

Under **Deployment defaults**, click **Restore defaults** and confirm. This removes
your tenant's name, logo and color and returns everyone in your tenant to the
deployment brand.

## Publish a branded login page

A branded login page gives your users a familiar address such as
`https://telemetra.example.com/login/your-company`.

1. Save your brand first. The login page shows the **saved** brand, not unsaved edits.
2. In **Branded login page**, enter a **Login address slug**: 3–63 lowercase
   letters, digits or hyphens (not at the start or end), for example `acme`.
3. Click **Publish login page**. The page shows the **Published address**.
4. Share that address with your users.

To change the address, enter a new slug and click **Update login address**. The old
address stops showing your brand and shows a usable default login page with a
notice instead. To stop sharing, click **Unpublish login page**. Your workspace
branding is not affected.

**Good to know**

- Your published name, logo and color become public. Devices, users and other
  settings stay private.
- The address only changes how the page looks. People sign in to whatever account
  their credentials belong to, so users from another tenant who use your page
  still land in their own workspace.
- Each slug can belong to one tenant only. If a slug is taken, choose another.
- If you have [single sign-on](single-sign-on.md) enabled, its sign-in button
  appears on your branded login page. It doesn't appear on the default login page.
- The page works on phones:

  ![The branded login page on a phone-sized screen](images/login-branded-mobile.png)

## Branded account emails

Account emails to your tenant's users carry your saved organization name and color:
account activation, account activated, password reset requested, password was
reset, account lockout and two-factor verification codes. Your name appears in the
subject, heading text and sign-off, and your color on the heading and button.

![A password reset email with the tenant's name and color](images/email-branded-reset.png)

There's nothing extra to set up: emails follow your saved brand as soon as you save
it. If you clear your name or color, emails go back to the deployment defaults.
System administrator emails always use the deployment brand.

Logos are not included in emails in this version, because many email clients block
embedded images.

## What customer users see

Customer users see your brand but cannot change it. The **Tenant branding** page is
not in their menu, and opening its address directly shows **Access Forbidden**.

| Customer workspace | Branding page as a customer |
| --- | --- |
| ![A customer user's workspace with the tenant brand](images/customer-workspace.png) | ![Access Forbidden shown to a customer user](images/customer-access-forbidden.png) |

## Troubleshooting

| Problem | What to do |
| --- | --- |
| Other users still see the old brand | They need to sign in again or reload the page. |
| **Save branding** is greyed out | Make a change first, or fix the field with an error message. |
| The logo was rejected | Use a PNG or JPEG under 512 KiB and 2048 × 2048 pixels. |
| The editor shows a loading error | The branding service is unavailable. Try again later or contact your deployment operator. |
| A slug is rejected | Use 3–63 lowercase letters, digits or internal hyphens, and pick one no other tenant uses. |

Not yet available: custom domains, and logos in emails.
