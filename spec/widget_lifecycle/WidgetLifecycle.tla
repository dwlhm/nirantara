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
(***************************************************************************)
EXTENDS Integers, FiniteSets

CONSTANTS Design, MaxId

None == 0
Ids  == 1..MaxId

VARIABLES
  alive,     \* launcher process is running
  host,      \* ids allocated in AppWidgetService for our host
  placed,    \* ids the launcher shows (persisted in prefs)
  pending,   \* id of the add in progress, as the launcher remembers it
  external,  \* a bind or configure activity of another app is on screen
  result,    \* "none" | "ok" | "cancel": activity result waiting to be delivered
  nextId

vars == <<alive, host, placed, pending, external, result, nextId>>

Init == /\ alive = TRUE /\ host = {} /\ placed = {} /\ pending = None
        /\ external = FALSE /\ result = "none" /\ nextId = 1

(* Allocate an id and bind it. Either it needs no activity and is placed at once, or a bind  *)
(* permission / configure activity of another app is opened.                                 *)
AddDirect == /\ alive /\ ~external /\ result = "none" /\ pending = None /\ nextId \in Ids
             /\ host' = host \cup {nextId} /\ placed' = placed \cup {nextId}
             /\ nextId' = nextId + 1
             /\ UNCHANGED <<alive, pending, external, result>>

AddViaActivity == /\ alive /\ ~external /\ result = "none" /\ pending = None /\ nextId \in Ids
                  /\ host' = host \cup {nextId} /\ pending' = nextId /\ external' = TRUE
                  /\ nextId' = nextId + 1
                  /\ UNCHANGED <<alive, placed, result>>

(* The other app's activity finishes; Android queues the result for the launcher. *)
ActivityFinishes(r) == /\ external /\ r \in {"ok", "cancel"}
                       /\ external' = FALSE /\ result' = r
                       /\ UNCHANGED <<alive, host, placed, pending, nextId>>

(* While another app is in front, the system may kill the launcher's process. *)
ProcessDeath == /\ alive
                /\ alive' = FALSE
                /\ pending' = IF Design = "current" THEN None ELSE pending
                /\ UNCHANGED <<host, placed, external, result, nextId>>

Restart == /\ ~alive
           /\ alive' = TRUE
           /\ host' = IF Design = "current" THEN host ELSE host \cap (placed \cup {pending})
           /\ UNCHANGED <<placed, pending, external, result, nextId>>

(* Cold start after the process died (no saved instance state): the activity result registry is  *)
(* gone, so a result can never be delivered. The fixed design abandons the pending add and runs    *)
(* the start-up sweep (MainActivity.onCreate -> sweepWidgetIds(freshStart = true)).               *)
FreshStart == /\ ~alive
              /\ alive' = TRUE /\ external' = FALSE /\ result' = "none" /\ pending' = None
              /\ host' = IF Design = "current" THEN host ELSE host \cap placed
              /\ UNCHANGED <<placed, nextId>>

(* onActivityResult. The current code ignores a result when its pending state is gone. *)
Deliver == /\ alive /\ result # "none"
           /\ IF pending = None
                THEN UNCHANGED <<host, placed>>
                ELSE IF result = "ok"
                       THEN placed' = placed \cup {pending} /\ UNCHANGED host
                       ELSE host' = host \ {pending} /\ UNCHANGED placed
           /\ pending' = None /\ result' = "none"
           /\ UNCHANGED <<alive, external, nextId>>

Remove(id) == /\ alive /\ id \in placed
              /\ placed' = placed \ {id} /\ host' = host \ {id}
              /\ UNCHANGED <<alive, pending, external, result, nextId>>

(* Provider app uninstalled: the service drops the id; the resume sweep drops the pref. *)
ProviderGone(id) == /\ id \in host
                    /\ host' = host \ {id}
                    /\ UNCHANGED <<alive, placed, pending, external, result, nextId>>

ResumeSweep == /\ alive
               /\ placed' = placed \cap host
               /\ UNCHANGED <<alive, host, pending, external, result, nextId>>

Next == \/ AddDirect \/ AddViaActivity \/ ProcessDeath \/ Restart \/ FreshStart \/ Deliver \/ ResumeSweep
        \/ \E r \in {"ok", "cancel"} : ActivityFinishes(r)
        \/ \E id \in Ids : Remove(id) \/ ProviderGone(id)

Spec == Init /\ [][Next]_vars

-----------------------------------------------------------------------------
TypeOK == /\ host \subseteq Ids /\ placed \subseteq Ids /\ pending \in Ids \cup {None}
          /\ result \in {"none", "ok", "cancel"}

(* When the launcher is running and nothing is in flight, every id allocated in the service is *)
(* either shown or the one add the launcher is still waiting for. Anything else is leaked:     *)
(* AppWidgetService keeps it, and its provider, alive forever.                                 *)
NoLeak == (alive /\ ~external /\ result = "none") => host \subseteq placed \cup {pending}

(* A configure activity that returned OK is honoured: the widget the user just set up is shown. *)
OkIsHonored == [][Deliver /\ result = "ok" => placed' # placed]_vars

=============================================================================
