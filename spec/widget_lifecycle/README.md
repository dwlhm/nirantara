# Widget id lifecycle (TLA+)

Allocation, bind/configure through another app's activity, process death while that activity is
on screen, restore (`Restart`) or cold start (`FreshStart`), result delivery, removal and provider
uninstall. The fixed design is implemented by `WidgetAddLedger` (app/src/main/.../data).

| Config | Design | Expected |
|---|---|---|
| `Current.cfg` | pending add kept in Compose `remember`, resume sweep only drops prefs | `NoLeak` violated (6-step trace: add via configure, process killed, restart, OK, result ignored, id leaked) |
| `Fixed.cfg` | pending add persisted before launch, sweep deletes host ids neither placed nor pending, cold start abandons the pending add | no error (236 distinct states) |

Run from the repository root:

    cd spec/widget_lifecycle && tlc -deadlock -config Current.cfg WidgetLifecycle.tla
    cd spec/widget_lifecycle && tlc -deadlock -config Fixed.cfg WidgetLifecycle.tla

Assumption: allocating the id and persisting the pending add happen together; a crash between the
two is covered by the start-up sweep, not by this model.
