# Freeze & Launch — implementation notes

## Operation model

Brex Booster's app-freeze flow is a user-selected sequence executed by the Shizuku UserService:

1. The Android UI exposes only launchable third-party applications. Home launchers, the default dialer and SMS app, enabled accessibility services, active device-admin packages, the current input method, supported games, Brex Booster, system apps, and known protected packages are filtered out. The privileged service independently rechecks device-critical roles where its Shizuku UserService context exposes those APIs; the package allowlist and third-party-package check are always applied.
2. The UI requires an explicit confirmation and displays the notification/background-sync warning.
3. The privileged service checks the batch (1–12 packages, distinct, syntactically valid, and not protected), and rechecks critical roles where supported by the UserService context.
4. The privileged service reads Android's third-party package list with a bounded 256 KiB output buffer and verifies every selected package is present there. If the list times out or exceeds the bound, the operation fails closed before making changes.
5. For each package, it requests `pm suspend --user 0 PACKAGE`, then `am force-stop --user 0 PACKAGE`. Each command is passed as a fixed argument array; no shell string interpolation is used.
6. If a step fails, the service attempts to unsuspend packages already suspended in that batch and returns a failure. Apps whose process was already force-stopped may need to be opened manually.
7. On full success, package names are saved locally. The user can later invoke `pm unsuspend --user 0 PACKAGE` through the **Unfreeze all** control. Restoration checks all installed packages (not only third-party packages), so a saved app remains restorable if an OS update changes its package classification. Entries for apps that have been uninstalled are discarded because no installed package remains suspended.

## Important Android semantics

Suspension and force-stop are not synonyms. Suspension blocks normal app interaction and hides notifications, but it does not guarantee that all background execution stops. Force-stop terminates the current app process. These operations can interrupt time-sensitive behavior such as messaging, notifications, synchronization, reminders, or timers. The UI therefore requires intentional user selection and confirmation.

There is no silent auto-restore when the game exits. The restore list is persistent and visible so the user can explicitly restore the apps. This prevents the app from claiming a restore happened when the booster process was stopped or the device was restarted.

## Security boundaries

- No `QUERY_ALL_PACKAGES`; only launcher and home intents plus explicit known packages are declared in package visibility.
- No generic AIDL shell method.
- No user-provided shell fragments.
- `FreezeCommandPolicy` rejects game package IDs, Brex Booster, Android packages, malformed identifiers, duplicates, and batches over 12.
- The service checks installed third-party packages independently of the UI.
- The device may reject suspend/unsuspend requests. Errors are returned; they are not converted to success.

## Recovery

If a suspension remains after a partial operation or app restart, return to Brex Booster, start Shizuku, grant permission, and retry **Unfreeze all**. If an app was removed while suspended or Android refuses the command, the saved entry remains visible for diagnosis.
