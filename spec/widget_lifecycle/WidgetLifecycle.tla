-------------------------- MODULE WidgetLifecycle --------------------------
(***************************************************************************)
(* Life of an app widget id between the launcher, AppWidgetService and the *)
(* bind / configure activities of other apps, including the launcher's     *)
(* process being killed while one of those activities is on screen.        *)
(*                                                                         *)
(* Design = "current": the pending add lives in Compose `remember` state   *)
(*   (LauncherScreen.kt pendingWidgetConfig) and the resume sweep only     *)
(*   drops prefs whose id the host no longer knows                         *)
(*   (LauncherViewModel.cleanupOrphanedWidgets).                           *)
(* Design = "fixed": the pending add is persisted before the activity is   *)
(*   launched, and the start-up sweep also deletes host ids that are       *)
(*   neither placed nor pending (AppWidgetHost.getAppWidgetIds).           *)
(*                                                                         *)
(* Pins: widgets another app asks to pin (PinItemActivity, PinWidgetFlow), *)
(*   which share the one pending slot with the home screen's add.          *)
(* Pins = "off": no pin requests (the model before pins existed).          *)
(* Pins = "unchecked": the first PinWidgetFlow. A pin is refused while     *)
(*   anything is pending, and the bind result completes whatever add is    *)
(*   pending, which may be the home screen's.                              *)
(* Pins = "checked": the pending add records its owner. A pin is refused   *)
(*   only while the home screen's add is pending and takes over an older   *)
(*   pin's add; a bind result completes the pending add only when it is    *)
(*   its own id, and otherwise frees that id.                              *)
(***************************************************************************)
EXTENDS Integers, FiniteSets

CONSTANTS Design, Pins, MaxId

None == 0
Ids  == 1..MaxId

VARIABLES
  alive,     \* launcher process is running
  host,      \* ids allocated in AppWidgetService for our host
  placed,    \* ids the launcher shows (persisted in prefs)
  pending,   \* id of the add in progress, as the launcher remembers it
  owner,     \* "none" | "home" | "pin": who started the pending add
  external,  \* a bind or configure activity of another app is on screen
  result,    \* "none" | "ok" | "cancel": activity result waiting to be delivered
  pinActs,   \* pin screens waiting on the bind dialog: [id, st], st "open" | "ok" | "cancel"
  nextId

vars == <<alive, host, placed, pending, owner, external, result, pinActs, nextId>>

Init == /\ alive = TRUE /\ host = {} /\ placed = {} /\ pending = None /\ owner = "none"
        /\ external = FALSE /\ result = "none" /\ pinActs = {} /\ nextId = 1

(* Allocate an id and bind it. Either it needs no activity and is placed at once, or a bind  *)
(* permission / configure activity of another app is opened. The home screen's ledger.begin   *)
(* overwrites the pending slot, so a pin's pending add is dropped here (its id is freed later). *)
AddDirect == /\ alive /\ ~external /\ result = "none" /\ owner # "home" /\ nextId \in Ids
             /\ host' = host \cup {nextId} /\ placed' = placed \cup {nextId}
             /\ pending' = None /\ owner' = "none"
             /\ nextId' = nextId + 1
             /\ UNCHANGED <<alive, external, result, pinActs>>

AddViaActivity == /\ alive /\ ~external /\ result = "none" /\ owner # "home" /\ nextId \in Ids
                  /\ host' = host \cup {nextId} /\ pending' = nextId /\ owner' = "home"
                  /\ external' = TRUE
                  /\ nextId' = nextId + 1
                  /\ UNCHANGED <<alive, placed, result, pinActs>>

(* The other app's activity finishes; Android queues the result for the launcher. *)
ActivityFinishes(r) == /\ external /\ r \in {"ok", "cancel"}
                       /\ external' = FALSE /\ result' = r
                       /\ UNCHANGED <<alive, host, placed, pending, owner, pinActs, nextId>>

(* While another app is in front, the system may kill the launcher's process. *)
ProcessDeath == /\ alive
                /\ alive' = FALSE
                /\ pending' = IF Design = "current" THEN None ELSE pending
                /\ owner' = IF Design = "current" THEN "none" ELSE owner
                /\ UNCHANGED <<host, placed, external, result, pinActs, nextId>>

Restart == /\ ~alive
           /\ alive' = TRUE
           /\ host' = IF Design = "current" THEN host ELSE host \cap (placed \cup {pending})
           /\ UNCHANGED <<placed, pending, owner, external, result, pinActs, nextId>>

(* Cold start after the process died (no saved instance state): the activity result registry is  *)
(* gone, so a result can never be delivered. The fixed design abandons the pending add and runs    *)
(* the start-up sweep (MainActivity.onCreate -> sweepWidgetIds(freshStart = true)). A pin      *)
(* screen restored later still gets its own bind result (its registry is its own).              *)
FreshStart == /\ ~alive
              /\ alive' = TRUE /\ external' = FALSE /\ result' = "none" /\ pending' = None
              /\ owner' = "none"
              /\ host' = IF Design = "current" THEN host ELSE host \cap placed
              /\ UNCHANGED <<placed, pinActs, nextId>>

(* onActivityResult. The current code ignores a result when its pending state is gone. *)
Deliver == /\ alive /\ result # "none"
           /\ IF pending = None
                THEN UNCHANGED <<host, placed>>
                ELSE IF result = "ok"
                       THEN placed' = placed \cup {pending} /\ UNCHANGED host
                       ELSE host' = host \ {pending} /\ UNCHANGED placed
           /\ pending' = None /\ owner' = "none" /\ result' = "none"
           /\ UNCHANGED <<alive, external, pinActs, nextId>>

Remove(id) == /\ alive /\ id \in placed
              /\ placed' = placed \ {id} /\ host' = host \ {id}
              /\ UNCHANGED <<alive, pending, owner, external, result, pinActs, nextId>>

(* Provider app uninstalled: the service drops the id; the resume sweep drops the pref. *)
ProviderGone(id) == /\ id \in host
                    /\ host' = host \ {id}
                    /\ UNCHANGED <<alive, placed, pending, owner, external, result, pinActs, nextId>>

ResumeSweep == /\ alive
               /\ placed' = placed \cap host
               /\ UNCHANGED <<alive, host, pending, owner, external, result, pinActs, nextId>>

-----------------------------------------------------------------------------
(* Pins (PinWidgetFlow). Each pin screen runs in the launcher's process; its own result       *)
(* registry survives a process death, so its bind result can arrive after any restart.        *)

(* Whether a new pin may start (PinWidgetFlow.start): "unchecked" refuses while anything is   *)
(* pending; "checked" only while the home screen's add is.                                   *)
PinMayStart == IF Pins = "checked" THEN owner # "home" ELSE pending = None

(* "checked" takes over an older pin's pending add: its id is freed before the new one.      *)
TakenOver == IF Pins = "checked" /\ owner = "pin" THEN {pending} ELSE {}

(* Bound without a dialog and accepted: placed at once. *)
PinDirect == /\ Pins # "off" /\ alive /\ PinMayStart /\ nextId \in Ids
             /\ host' = (host \ TakenOver) \cup {nextId} /\ placed' = placed \cup {nextId}
             /\ pending' = None /\ owner' = "none"
             /\ nextId' = nextId + 1
             /\ UNCHANGED <<alive, external, result, pinActs>>

(* The system bind dialog has to run. *)
PinViaBind == /\ Pins # "off" /\ alive /\ PinMayStart /\ nextId \in Ids
              /\ host' = (host \ TakenOver) \cup {nextId}
              /\ pending' = nextId /\ owner' = "pin"
              /\ pinActs' = pinActs \cup {[id |-> nextId, st |-> "open"]}
              /\ nextId' = nextId + 1
              /\ UNCHANGED <<alive, placed, external, result>>

PinDialogFinishes(a, r) == /\ a \in pinActs /\ a.st = "open"
                           /\ pinActs' = (pinActs \ {a}) \cup {[id |-> a.id, st |-> r]}
                           /\ UNCHANGED <<alive, host, placed, pending, owner, external, result, nextId>>

(* Frees [id] unless it is shown or pending (WidgetAddLedger.release). *)
Release(id) == IF id \in placed \/ id = pending THEN host ELSE host \ {id}

(* onBindResult. "checked" completes only its own pending add; "unchecked" completes whatever *)
(* is pending.                                                                               *)
PinDeliver(a) ==
  /\ alive /\ a \in pinActs /\ a.st \in {"ok", "cancel"}
  /\ LET target == IF Pins = "checked" THEN (IF pending = a.id THEN a.id ELSE None) ELSE pending
     IN IF target = None
          THEN /\ host' = IF Pins = "checked" THEN Release(a.id) ELSE host
               /\ UNCHANGED <<placed, pending, owner>>
          ELSE /\ IF a.st = "ok"
                    THEN placed' = placed \cup {target} /\ UNCHANGED host
                    ELSE host' = host \ {target} /\ UNCHANGED placed
               /\ pending' = None /\ owner' = "none"
  /\ pinActs' = pinActs \ {a}
  /\ UNCHANGED <<alive, external, result, nextId>>

(* The pin screen is destroyed for good before its result arrives (onDestroy, isFinishing):  *)
(* PinWidgetFlow.abandon. "checked" also frees its id when another add replaced its pending. *)
PinGone(a) ==
  /\ alive /\ a \in pinActs
  /\ IF pending = a.id
       THEN host' = host \ {a.id} /\ pending' = None /\ owner' = "none"
       ELSE /\ host' = IF Pins = "checked" THEN Release(a.id) ELSE host
            /\ UNCHANGED <<pending, owner>>
  /\ pinActs' = pinActs \ {a}
  /\ UNCHANGED <<alive, placed, external, result, nextId>>

Next == \/ AddDirect \/ AddViaActivity \/ ProcessDeath \/ Restart \/ FreshStart \/ Deliver \/ ResumeSweep
        \/ \E r \in {"ok", "cancel"} : ActivityFinishes(r)
        \/ \E id \in Ids : Remove(id) \/ ProviderGone(id)
        \/ PinDirect \/ PinViaBind
        \/ \E a \in pinActs : PinDeliver(a) \/ PinGone(a) \/ \E r \in {"ok", "cancel"} : PinDialogFinishes(a, r)

Spec == Init /\ [][Next]_vars

-----------------------------------------------------------------------------
TypeOK == /\ host \subseteq Ids /\ placed \subseteq Ids /\ pending \in Ids \cup {None}
          /\ owner \in {"none", "home", "pin"} /\ (pending = None) = (owner = "none")
          /\ result \in {"none", "ok", "cancel"}
          /\ pinActs \subseteq [id : Ids, st : {"open", "ok", "cancel"}]

(* When the launcher is running and nothing is in flight, every id allocated in the service is *)
(* either shown or the one add the launcher is still waiting for. Anything else is leaked:     *)
(* AppWidgetService keeps it, and its provider, alive forever.                                 *)
NoLeak == (alive /\ ~external /\ result = "none" /\ pinActs = {}) => host \subseteq placed \cup {pending}

(* A configure activity that returned OK is honoured: the widget the user just set up is shown. *)
OkIsHonored == [][Deliver /\ result = "ok" => placed' # placed]_vars

(* A pin's bind result touches only its own id: it never places, or frees, another add's widget. *)
PinTouchesOnlyItsId == [][\A a \in pinActs : PinDeliver(a) => /\ placed' \ placed \subseteq {a.id}
                                                              /\ host \ host' \subseteq {a.id}]_vars

(* A pin is refused only while the home screen's own add really waits for its activity. *)
PinRefusedOnlyForHome == (alive /\ owner = "home") => (external \/ result # "none")

(* An older pin's dialog left open never blocks a new pin. *)
PinNeverBlocksPin == (Pins # "off" /\ alive /\ owner = "pin") => PinMayStart

=============================================================================
