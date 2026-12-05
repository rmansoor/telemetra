# Device groups and read-only operators

Updated: 2026-12-04 for Telemetra v0.1.0. For tenant administrators and operators.

Device groups let you organize a customer's devices and give field operators
read-only access to just the devices they look after, such as one site's pumps,
without showing them the rest of the customer's equipment.

## How it works

1. You create a **draft group** for a customer and add some of that customer's
   devices to it.
2. You add customer users to the group as **draft operators**. Preparing an
   assignment doesn't change anyone's access yet.
3. When you **restrict an operator**, their access is narrowed to read-only access
   to the devices in their groups.

Once an operator is restricted, group changes take effect for them immediately:
add a device and they can see it, remove one and they can't. If you remove every
assignment, the operator sees no devices.

## Manage groups (administrators)

Open **Enterprise → Device groups**.

![The device groups page showing a group with its devices and a restricted operator](images/device-group-details.png)

**Create a group:** under **Create a draft group**, enter a **Group name**, choose the
**Customer** and click **Create draft group**. Each customer's group names must be
unique.

**Work with a group:** select it under **Your groups**. In its details you can:

- rename it with **Rename group** and **Save name**;
- add a device with **Device to add** and **Add device**, or remove one with **Remove**;
- add an operator with **Operator to prepare** and **Add draft operator**;
- delete the group with **Delete draft group**, after confirming.

Devices and operators must belong to the group's customer. The choices offered
follow that customer automatically.

### Restrict an operator

Restriction is what turns a prepared assignment into real, limited access.

1. Add the customer user to one or more groups as a draft operator.
2. Choose **Restrict operator** for that user and read the confirmation.
3. Confirm. The operator's entry shows **Read-only access active**.

> **Restriction is one-way.** There is no control to lift it. To change what a
> restricted operator can see, change their group memberships. Removing all of
> them leaves the operator with no device access. Only restrict accounts that
> should stay limited.

## Use the operator workspace (operators)

When a restricted operator signs in, Telemetra opens **Assigned devices**. This is
their whole workspace.

![The operator workspace listing two assigned devices](images/operator-assigned-devices.png)

- **Search assigned devices** narrows the list. **Refresh** reloads it.
- **View telemetry** shows a device's latest readings, which update live while the
  panel is open.

![Live telemetry for an assigned device](images/operator-telemetry.png)

Access is read-only. Operators cannot see devices outside their groups,
dashboards, other entities or device credentials, and cannot send commands or
change anything. If an administrator removes a device from their group, it
disappears from the list and its live updates stop.

## Troubleshooting

| Problem | What to do |
| --- | --- |
| An operator still sees the customer's full workspace | Preparing an assignment doesn't change access. Restrict the operator. |
| A device or user isn't offered for a group | It belongs to a different customer from the group. |
| An operator sees no devices | They have no remaining group assignments, or their groups are empty. Add them to a group with devices. |
| An operator needs broader access again | Restriction can't be undone from the UI. Create a separate, unrestricted account for broader work. |
| A customer user can't open Device groups | Only tenant administrators manage groups. |
