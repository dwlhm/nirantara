# Widget id lifecycle (TLA+)

Allocation, bind/configure through another app's activity, process death while that activity is
on screen, restore (`Restart`) or cold start (`FreshStart`), result delivery, removal and provider
uninstall, and widgets pinned from other apps. The fixed design is implemented by
`WidgetAddLedger` (app/src/main/.../data), the pin design by `PinWidgetFlow` on top of it.
`Current.cfg` and `Fixed.cfg` set `Pins = "off"`, which leaves the model as it was before pins.

| Config | Design | Expected |
|---|---|---|
| `Current.cfg` | pending add kept in Compose `remember`, resume sweep only drops prefs | `NoLeak` violated (6-step trace: add via configure, process killed, restart, OK, result ignored, id leaked) |
| `Fixed.cfg` | pending add persisted before launch, sweep deletes host ids neither placed nor pending, cold start abandons the pending add | no error (236 distinct states) |
| `PinUnchecked.cfg` | plus widgets pinned from other apps (`PinWidgetFlow`, first version): a pin is refused while anything is pending, and its bind result completes whatever add is pending | `PinNeverBlocksPin` violated (5 states: an older pin's open dialog refuses a new pin). Without that invariant, `NoLeak` (dialog open, home adds directly, pin screen closed, id 1 left) and `PinTouchesOnlyItsId` (dialog open, home adds via activity, dialog OK places the home screen's widget 2) fail too |
| `Pin.cfg` | pending add records its owner: a pin is refused only while the home screen's add is pending and takes over an older pin's; a bind result completes only its own id and otherwise frees it (`WidgetAddLedger.release`) | no error (2198 distinct states) |

Run from the repository root:

    cd spec/widget_lifecycle && tlc -deadlock -config Current.cfg WidgetLifecycle.tla
    cd spec/widget_lifecycle && tlc -deadlock -config Fixed.cfg WidgetLifecycle.tla
    cd spec/widget_lifecycle && tlc -deadlock -config PinUnchecked.cfg WidgetLifecycle.tla
    cd spec/widget_lifecycle && tlc -deadlock -config Pin.cfg WidgetLifecycle.tla

Assumption: allocating the id and persisting the pending add happen together; a crash between the
two is covered by the start-up sweep, not by this model.
