# Telemetra user guides

Updated: 2026-12-04 for Telemetra v0.1.0.

These guides explain how to use Telemetra's enterprise features day to day. They
are written for tenant administrators, customer users and device operators. The
screenshots come from a test deployment, so organization names, devices and
addresses will differ from yours.

## Who does what

| Role | What they can do |
| --- | --- |
| **Tenant administrator** | Brands the workspace and login page, connects single sign-on, sets up user provisioning, organizes device groups and restricts operators. Enterprise features live under **Enterprise** in the left menu. |
| **Customer user** | Works in the tenant's branded workspace with customer permissions. Cannot change branding or enterprise settings. |
| **Read-only operator** | A customer user an administrator has restricted to assigned device groups. Sees only those devices and their live telemetry. |

## Guides

| Guide | Covers |
| --- | --- |
| [Brand your workspace and login page](branding.md) | Organization name, logo and color; a shareable branded login address |
| [Sign in with your organization's identity provider](single-sign-on.md) | OpenID Connect single sign-on and identity links |
| [Provision users automatically with SCIM](user-provisioning.md) | Creating, updating and deactivating customer users from an identity provider |
| [Device groups and read-only operators](device-groups-and-operators.md) | Grouping customer devices, restricting operators, and the operator workspace |
| [Ask questions about your devices with Telemetra MCP](mcp.md) | Connecting an approved AI client (pilot) |
| [MCP audit records](mcp-audit.md) | Reviewing MCP access records |

## Availability

The **Enterprise** menu appears only when your deployment includes the Telemetra
enterprise extension and your operator has enabled the feature. If a page
described here is missing, ask the person who runs your Telemetra deployment.
