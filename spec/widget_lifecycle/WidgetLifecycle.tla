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
(*                                                                         *)
(* SpaceDesign: top widgets per space (the Spaces spec). Each placed id    *)
(*   belongs to one space; an add lands in the space that was active when  *)
(*   it started, which the pending add records.                            *)
(* SpaceDesign = "off": only Biasa, no space actions (the model before     *)
(*   spaces existed).                                                      *)
(* SpaceDesign = "fixed": deleting a space frees its ids and cancels an    *)
(*   add pending for it.                                                   *)
(* Mutants that must fail: "keepIds" (delete drops the placements but not  *)
(*   the host ids), "activeAtResult" (a result lands in the space active   *)
(*   when it arrives), "keepPending" (delete leaves a pending add for the  *)
(*   deleted space).                                                       *)
(***************************************************************************)
EXTENDS Integers, FiniteSets

CONSTANTS Design, Pins, MaxId, SpaceDesign

None == 0
Ids  == 1..MaxId

Biasa    == "biasa"
SpaceIds == {Biasa, "s1", "s2"}
NoSpace  == "-"

VARIABLES
  alive,        \* launcher process is running
  host,         \* ids allocated in AppWidgetService for our host
  at,           \* id -> the space it is shown in, or NoSpace (persisted in prefs)
  pending,      \* id of the add in progress, as the launcher remembers it
  pendingSpace, \* space the pending add will land in (PendingWidgetAdd.spaceId), or NoSpace
  owner,        \* "none" | "home" | "pin": who started the pending add
  external,     \* a bind or configure activity of another app is on screen
  result,       \* "none" | "ok" | "cancel": activity result waiting to be delivered
  pinActs,      \* pin screens waiting on the bind dialog: [id, st], st "open" | "ok" | "cancel"
  nextId,
  spaces,       \* spaces that exist
  made,         \* spaces ever created; a deleted space id is never reused
  active,       \* the space on screen
  origin,       \* ghost: id -> the space active when its add started
  cancelled     \* ghost: the home add whose result is on its way was cancelled by DeleteSpace

vars == <<alive, host, at, pending, pendingSpace, owner, external, result, pinActs, nextId,
          spaces, made, active, origin, cancelled>>

spaceVars == <<spaces, made, active>>

Placed == {i \in Ids : at[i] # NoSpace}

Place(S, sp) == [i \in Ids |-> IF i \in S THEN sp ELSE at[i]]
Unplace(S)   == [i \in Ids |-> IF i \in S THEN NoSpace ELSE at[i]]

(* Where a delivered result lands: the space recorded when the add started, or, in the mutant, *)
(* whatever space is on screen when the result arrives.                                        *)
LandingSpace == IF SpaceDesign = "activeAtResult" THEN active ELSE pendingSpace

Init == /\ alive = TRUE /\ host = {} /\ at = [i \in Ids |-> NoSpace]
        /\ pending = None /\ pendingSpace = NoSpace /\ owner = "none"
        /\ external = FALSE /\ result = "none" /\ pinActs = {} /\ nextId = 1
        /\ spaces = {Biasa} /\ made = {Biasa} /\ active = Biasa
        /\ origin = [i \in Ids |-> NoSpace] /\ cancelled = FALSE

(* Allocate an id and bind it. Either it needs no activity and is placed at once, or a bind  *)
(* permission / configure activity of another app is opened. The home screen's ledger.begin   *)
(* overwrites the pending slot, so a pin's pending add is dropped here (its id is freed later). *)
AddDirect == /\ alive /\ ~external /\ result = "none" /\ owner # "home" /\ nextId \in Ids
             /\ host' = host \cup {nextId} /\ at' = Place({nextId}, active)
             /\ origin' = [origin EXCEPT ![nextId] = active]
             /\ pending' = None /\ pendingSpace' = NoSpace /\ owner' = "none"
             /\ nextId' = nextId + 1
             /\ UNCHANGED <<alive, external, result, pinActs, spaceVars, cancelled>>

AddViaActivity == /\ alive /\ ~external /\ result = "none" /\ owner # "home" /\ nextId \in Ids
                  /\ host' = host \cup {nextId} /\ pending' = nextId /\ owner' = "home"
                  /\ pendingSpace' = active /\ origin' = [origin EXCEPT ![nextId] = active]
                  /\ external' = TRUE
                  /\ nextId' = nextId + 1
                  /\ UNCHANGED <<alive, at, result, pinActs, spaceVars, cancelled>>

(* The other app's activity finishes; Android queues the result for the launcher. *)
ActivityFinishes(r) == /\ external /\ r \in {"ok", "cancel"}
                       /\ external' = FALSE /\ result' = r
                       /\ UNCHANGED <<alive, host, at, pending, pendingSpace, owner, pinActs, nextId,
                                      spaceVars, origin, cancelled>>

(* While another app is in front, the system may kill the launcher's process. *)
ProcessDeath == /\ alive
                /\ alive' = FALSE
                /\ pending' = IF Design = "current" THEN None ELSE pending
                /\ pendingSpace' = IF Design = "current" THEN NoSpace ELSE pendingSpace
                /\ owner' = IF Design = "current" THEN "none" ELSE owner
                /\ UNCHANGED <<host, at, external, result, pinActs, nextId, spaceVars, origin, cancelled>>

Restart == /\ ~alive
           /\ alive' = TRUE
           /\ host' = IF Design = "current" THEN host ELSE host \cap (Placed \cup {pending})
           /\ UNCHANGED <<at, pending, pendingSpace, owner, external, result, pinActs, nextId,
                          spaceVars, origin, cancelled>>

(* Cold start after the process died (no saved instance state): the activity result registry is  *)
(* gone, so a result can never be delivered. The fixed design abandons the pending add and runs    *)
(* the start-up sweep (MainActivity.onCreate -> sweepWidgetIds(freshStart = true)). A pin      *)
(* screen restored later still gets its own bind result (its registry is its own).              *)
FreshStart == /\ ~alive
              /\ alive' = TRUE /\ external' = FALSE /\ result' = "none" /\ pending' = None
              /\ pendingSpace' = NoSpace /\ owner' = "none" /\ cancelled' = FALSE
              /\ host' = IF Design = "current" THEN host ELSE host \cap Placed
              /\ UNCHANGED <<at, pinActs, nextId, spaceVars, origin>>

(* onActivityResult. The current code ignores a result when its pending state is gone. *)
Deliver == /\ alive /\ result # "none"
           /\ IF pending = None
                THEN UNCHANGED <<host, at>>
                ELSE IF result = "ok"
                       THEN at' = Place({pending}, LandingSpace) /\ UNCHANGED host
                       ELSE host' = host \ {pending} /\ UNCHANGED at
           /\ pending' = None /\ pendingSpace' = NoSpace /\ owner' = "none" /\ result' = "none"
           /\ cancelled' = FALSE
           /\ UNCHANGED <<alive, external, pinActs, nextId, spaceVars, origin>>

Remove(id) == /\ alive /\ id \in Placed
              /\ at' = Unplace({id}) /\ host' = host \ {id}
              /\ UNCHANGED <<alive, pending, pendingSpace, owner, external, result, pinActs, nextId,
                             spaceVars, origin, cancelled>>

(* Provider app uninstalled: the service drops the id; the resume sweep drops the pref. *)
ProviderGone(id) == /\ id \in host
                    /\ host' = host \ {id}
                    /\ UNCHANGED <<alive, at, pending, pendingSpace, owner, external, result, pinActs,
                                   nextId, spaceVars, origin, cancelled>>

ResumeSweep == /\ alive
               /\ at' = Unplace(Placed \ host)
               /\ UNCHANGED <<alive, host, pending, pendingSpace, owner, external, result, pinActs,
                              nextId, spaceVars, origin, cancelled>>

-----------------------------------------------------------------------------
(* Pins (PinWidgetFlow). Each pin screen runs in the launcher's process; its own result       *)
(* registry survives a process death, so its bind result can arrive after any restart.        *)

(* Whether a new pin may start (PinWidgetFlow.start): "unchecked" refuses while anything is   *)
(* pending; "checked" only while the home screen's add is.                                   *)
PinMayStart == IF Pins = "checked" THEN owner # "home" ELSE pending = None

(* "checked" takes over an older pin's pending add: its id is freed before the new one.      *)
TakenOver == IF Pins = "checked" /\ owner = "pin" THEN {pending} ELSE {}

(* Bound without a dialog and accepted: placed at once, in the space on screen. *)
PinDirect == /\ Pins # "off" /\ alive /\ PinMayStart /\ nextId \in Ids
             /\ host' = (host \ TakenOver) \cup {nextId} /\ at' = Place({nextId}, active)
             /\ origin' = [origin EXCEPT ![nextId] = active]
             /\ pending' = None /\ pendingSpace' = NoSpace /\ owner' = "none"
             /\ nextId' = nextId + 1
             /\ UNCHANGED <<alive, external, result, pinActs, spaceVars, cancelled>>

(* The system bind dialog has to run. *)
PinViaBind == /\ Pins # "off" /\ alive /\ PinMayStart /\ nextId \in Ids
              /\ host' = (host \ TakenOver) \cup {nextId}
              /\ pending' = nextId /\ pendingSpace' = active /\ owner' = "pin"
              /\ origin' = [origin EXCEPT ![nextId] = active]
              /\ pinActs' = pinActs \cup {[id |-> nextId, st |-> "open"]}
              /\ nextId' = nextId + 1
              /\ UNCHANGED <<alive, at, external, result, spaceVars, cancelled>>

PinDialogFinishes(a, r) == /\ a \in pinActs /\ a.st = "open"
                           /\ pinActs' = (pinActs \ {a}) \cup {[id |-> a.id, st |-> r]}
                           /\ UNCHANGED <<alive, host, at, pending, pendingSpace, owner, external, result,
                                          nextId, spaceVars, origin, cancelled>>

(* Frees [id] unless it is shown or pending (WidgetAddLedger.release). *)
Release(id) == IF id \in Placed \/ id = pending THEN host ELSE host \ {id}

(* onBindResult. "checked" completes only its own pending add; "unchecked" completes whatever *)
(* is pending.                                                                               *)
PinDeliver(a) ==
  /\ alive /\ a \in pinActs /\ a.st \in {"ok", "cancel"}
  /\ LET target == IF Pins = "checked" THEN (IF pending = a.id THEN a.id ELSE None) ELSE pending
     IN IF target = None
          THEN /\ host' = IF Pins = "checked" THEN Release(a.id) ELSE host
               /\ UNCHANGED <<at, pending, pendingSpace, owner>>
          ELSE /\ IF a.st = "ok"
                    THEN at' = Place({target}, LandingSpace) /\ UNCHANGED host
                    ELSE host' = host \ {target} /\ UNCHANGED at
               /\ pending' = None /\ pendingSpace' = NoSpace /\ owner' = "none"
  /\ pinActs' = pinActs \ {a}
  /\ UNCHANGED <<alive, external, result, nextId, spaceVars, origin, cancelled>>

(* The pin screen is destroyed for good before its result arrives (onDestroy, isFinishing):  *)
(* PinWidgetFlow.abandon. "checked" also frees its id when another add replaced its pending. *)
PinGone(a) ==
  /\ alive /\ a \in pinActs
  /\ IF pending = a.id
       THEN host' = host \ {a.id} /\ pending' = None /\ pendingSpace' = NoSpace /\ owner' = "none"
       ELSE /\ host' = IF Pins = "checked" THEN Release(a.id) ELSE host
            /\ UNCHANGED <<pending, pendingSpace, owner>>
  /\ pinActs' = pinActs \ {a}
  /\ UNCHANGED <<alive, at, external, result, nextId, spaceVars, origin, cancelled>>

-----------------------------------------------------------------------------
(* Spaces. Switching and deleting may happen while another app's activity is on screen (the  *)
(* user can go home with it still open), which over-approximates what the launcher allows.   *)

Switch(s) == /\ SpaceDesign # "off" /\ alive /\ s \in spaces /\ s # active
             /\ active' = s
             /\ UNCHANGED <<alive, host, at, pending, pendingSpace, owner, external, result, pinActs,
                            nextId, spaces, made, origin, cancelled>>

CreateSpace(s) == /\ SpaceDesign # "off" /\ alive /\ s \in SpaceIds \ made
                  /\ spaces' = spaces \cup {s} /\ made' = made \cup {s}
                  /\ UNCHANGED <<alive, host, at, pending, pendingSpace, owner, external, result, pinActs,
                                 nextId, active, origin, cancelled>>

(* Deleting a space frees every id shown in it (AppWidgetHost.deleteAppWidgetId) and cancels an *)
(* add pending for it; its activity's result is then ignored. Biasa cannot be deleted.          *)
DeleteSpace(s) ==
  /\ SpaceDesign # "off" /\ alive /\ s \in spaces \ {Biasa}
  /\ LET mine   == {i \in Placed : at[i] = s}
         cancel == pending # None /\ pendingSpace = s /\ SpaceDesign # "keepPending"
         freed  == mine \cup (IF cancel THEN {pending} ELSE {})
     IN /\ at' = Unplace(mine)
        /\ host' = IF SpaceDesign = "keepIds" THEN host ELSE host \ freed
        /\ pending' = IF cancel THEN None ELSE pending
        /\ pendingSpace' = IF cancel THEN NoSpace ELSE pendingSpace
        /\ owner' = IF cancel THEN "none" ELSE owner
        /\ cancelled' = (cancelled \/ (cancel /\ owner = "home"))
  /\ spaces' = spaces \ {s}
  /\ active' = IF active = s THEN Biasa ELSE active
  /\ UNCHANGED <<alive, external, result, pinActs, nextId, made, origin>>

Next == \/ AddDirect \/ AddViaActivity \/ ProcessDeath \/ Restart \/ FreshStart \/ Deliver \/ ResumeSweep
        \/ \E r \in {"ok", "cancel"} : ActivityFinishes(r)
        \/ \E id \in Ids : Remove(id) \/ ProviderGone(id)
        \/ PinDirect \/ PinViaBind
        \/ \E a \in pinActs : PinDeliver(a) \/ PinGone(a) \/ \E r \in {"ok", "cancel"} : PinDialogFinishes(a, r)
        \/ \E s \in SpaceIds : Switch(s) \/ CreateSpace(s) \/ DeleteSpace(s)

Spec == Init /\ [][Next]_vars

-----------------------------------------------------------------------------
TypeOK == /\ host \subseteq Ids /\ at \in [Ids -> SpaceIds \cup {NoSpace}] /\ pending \in Ids \cup {None}
          /\ owner \in {"none", "home", "pin"} /\ (pending = None) = (owner = "none")
          /\ pendingSpace \in SpaceIds \cup {NoSpace} /\ (pending = None) = (pendingSpace = NoSpace)
          /\ result \in {"none", "ok", "cancel"}
          /\ pinActs \subseteq [id : Ids, st : {"open", "ok", "cancel"}]
          /\ Biasa \in spaces /\ spaces \subseteq made /\ made \subseteq SpaceIds
          /\ active \in SpaceIds /\ origin \in [Ids -> SpaceIds \cup {NoSpace}] /\ cancelled \in BOOLEAN

(* When the launcher is running and nothing is in flight, every id allocated in the service is *)
(* either shown or the one add the launcher is still waiting for. Anything else is leaked:     *)
(* AppWidgetService keeps it, and its provider, alive forever.                                 *)
NoLeak == (alive /\ ~external /\ result = "none" /\ pinActs = {}) => host \subseteq Placed \cup {pending}

(* A configure activity that returned OK is honoured: the widget the user just set up is shown, *)
(* unless its space was deleted while the activity was open.                                    *)
OkIsHonored == [][Deliver /\ result = "ok" /\ ~cancelled => Placed' # Placed]_vars

(* A pin's bind result touches only its own id: it never places, or frees, another add's widget. *)
PinTouchesOnlyItsId == [][\A a \in pinActs : PinDeliver(a) => /\ Placed' \ Placed \subseteq {a.id}
                                                              /\ host \ host' \subseteq {a.id}]_vars

(* A pin is refused only while the home screen's own add really waits for its activity. *)
PinRefusedOnlyForHome == (alive /\ owner = "home") => (external \/ result # "none")

(* An older pin's dialog left open never blocks a new pin. *)
PinNeverBlocksPin == (Pins # "off" /\ alive /\ owner = "pin") => PinMayStart

(* The space on screen exists. *)
ActiveExists == active \in spaces

(* Every shown widget belongs to a space that exists. *)
PlacedInLiveSpace == \A i \in Placed : at[i] \in spaces

(* A widget lands in the space that was active when its add started, never where the user *)
(* happened to be when the result came back.                                               *)
LandsWhereStarted == \A i \in Placed : at[i] = origin[i]

=============================================================================
