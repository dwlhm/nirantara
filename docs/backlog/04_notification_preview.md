# Product Backlog: Inline Notification Preview

| Metadata | Details |
| :--- | :--- |
| **Spec ID** | `SPEC-04` |
| **Feature Title** | Inline Notification Preview |
| **Status** | `Future Horizon` |
| **Priority** | Low |
| **Target Component** | Home Screen / Favorites List / Notification Listener |

---

## 1. Problem Statement

Niagara Launcher shows notification content (title, text, reply) inline next to a favorite app.
Nirantara currently shows only a badge dot for apps with an active notification.

## 2. Current State

- `LauncherNotificationListenerService` publishes only `packagesWithNotifications: StateFlow<Set<String>>`.
- Notification extras are read only to decide whether a notification has visible content; the
  title and text are never stored.
- An earlier model (`AppNotificationModel` with `title`, `text`, `postTime`, `isClearable`) was
  removed because no UI consumed it. Recover it from git history if this spec is picked up.

## 3. Open Questions Before Spec

- Does an inline preview violate **The Zero-Pixel Idle Rule**? Content the user did not request
  would appear on the idle home screen.
- Privacy: content on the home screen is visible to anyone holding the unlocked phone.
- Scope: preview only, or also expand / dismiss / inline reply?
