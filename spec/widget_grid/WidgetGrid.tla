---------------------------- MODULE WidgetGrid ----------------------------
(***************************************************************************)
(* Widget grid of the Nirantara home screen (design B, docs/design).       *)
(* Widgets occupy rectangles of cells. While one widget is dragged, the    *)
(* ghost sits on the valid slot nearest the finger and every other widget  *)
(* is shown at its final position (the preview); dropping commits it.      *)
(*                                                                         *)
(* Reflow: a widget whose rectangle does not meet the ghost keeps its      *)
(* cell; each displaced widget, in a fixed order, takes the free rectangle *)
(* nearest its old position (ties: upper row, then left column).           *)
(***************************************************************************)
EXTENDS Integers, Sequences, FiniteSets

CONSTANTS Cols, Rows, Order, InitSize, SizeChoices

Widgets == {Order[i] : i \in 1..Len(Order)}
None    == <<-1, -1>>
NoWidget == "none"
Cells   == (0..Cols-1) \X (0..Rows-1)

VARIABLES pos, size, mode, dragged, ghost, preview
vars == <<pos, size, mode, dragged, ghost, preview>>

Fits(p, s)  == p[1] >= 0 /\ p[2] >= 0 /\ p[1] + s[1] <= Cols /\ p[2] + s[2] <= Rows
Rect(p, s)  == {c \in Cells : p[1] <= c[1] /\ c[1] < p[1] + s[1] /\ p[2] <= c[2] /\ c[2] < p[2] + s[2]}
Placed(P)   == {w \in Widgets : P[w] # None}
Occ(P, W)   == UNION {Rect(P[w], size[w]) : w \in W}

Dist(p, q)  == 25 * (p[1] - q[1]) * (p[1] - q[1]) + 36 * (p[2] - q[2]) * (p[2] - q[2])
Before(p, q, o) == \/ Dist(p, o) < Dist(q, o)
                   \/ Dist(p, o) = Dist(q, o) /\ (p[2] < q[2] \/ (p[2] = q[2] /\ p[1] < q[1]))
Nearest(C, o) == CHOOSE p \in C : \A q \in C : p = q \/ Before(p, q, o)

FreeSlots(s, occ) == {p \in Cells : Fits(p, s) /\ Rect(p, s) \cap occ = {}}

(* Places the displaced widgets one by one; returns <<ok, layout>>. *)
RECURSIVE PlaceAll(_, _, _)
PlaceAll(seq, P, occ) ==
  IF seq = <<>> THEN <<TRUE, P>>
  ELSE LET w    == Head(seq)
           free == FreeSlots(size[w], occ)
       IN IF free = {} THEN <<FALSE, P>>
          ELSE LET n == Nearest(free, pos[w])
               IN PlaceAll(Tail(seq), [P EXCEPT ![w] = n], occ \cup Rect(n, size[w]))

Reflow(d, t) ==
  LET dRect     == Rect(t, size[d])
      keep      == {w \in Placed(pos) \ {d} : Rect(pos[w], size[w]) \cap dRect = {}}
      displaced == SelectSeq(Order, LAMBDA w : w \in Placed(pos) /\ w # d /\ w \notin keep)
      base      == [w \in Widgets |-> IF w = d THEN t ELSE IF w \in keep THEN pos[w] ELSE None]
  IN PlaceAll(displaced, base, dRect \cup Occ(pos, keep))

ValidTargets(d) == {t \in Cells : Fits(t, size[d]) /\ Reflow(d, t)[1]}

-----------------------------------------------------------------------------
Init == /\ pos = [w \in Widgets |-> None]
        /\ size = InitSize
        /\ mode = "idle"
        /\ dragged = NoWidget
        /\ ghost = None
        /\ preview = [w \in Widgets |-> None]

Add(w) == /\ mode = "idle" /\ w \notin Placed(pos)
          /\ LET free == FreeSlots(size[w], Occ(pos, Placed(pos)))
             IN /\ free # {}
                /\ pos' = [pos EXCEPT ![w] = Nearest(free, <<0, 0>>)]
          /\ UNCHANGED <<size, mode, dragged, ghost, preview>>

Remove(w) == /\ mode = "idle" /\ w \in Placed(pos)
             /\ pos' = [pos EXCEPT ![w] = None]
             /\ UNCHANGED <<size, mode, dragged, ghost, preview>>

Resize(w, s) == /\ mode = "idle" /\ w \in Placed(pos) /\ s \in SizeChoices
                /\ Fits(pos[w], s)
                /\ Rect(pos[w], s) \cap Occ(pos, Placed(pos) \ {w}) = {}
                /\ size' = [size EXCEPT ![w] = s]
                /\ UNCHANGED <<pos, mode, dragged, ghost, preview>>

StartDrag(w) == /\ mode = "idle" /\ w \in Placed(pos)
                /\ mode' = "drag" /\ dragged' = w
                /\ ghost' = pos[w] /\ preview' = pos
                /\ UNCHANGED <<pos, size>>

(* The ghost snaps to the valid target nearest the finger. Every valid target is the nearest one   *)
(* for a finger resting on it, so the reachable ghosts are exactly ValidTargets: Hover ranges over  *)
(* them directly instead of over every finger cell.                                                 *)
Hover(t) == /\ mode = "drag"
            /\ t \in ValidTargets(dragged)
            /\ ghost' = t
            /\ preview' = Reflow(dragged, t)[2]
            /\ UNCHANGED <<pos, size, mode, dragged>>

Drop == /\ mode = "drag"
        /\ pos' = preview
        /\ mode' = "idle" /\ dragged' = NoWidget /\ ghost' = None
        /\ preview' = [w \in Widgets |-> None]
        /\ UNCHANGED size

Cancel == /\ mode = "drag"
          /\ mode' = "idle" /\ dragged' = NoWidget /\ ghost' = None
          /\ preview' = [w \in Widgets |-> None]
          /\ UNCHANGED <<pos, size>>

Next == \/ \E w \in Widgets : Add(w) \/ Remove(w) \/ StartDrag(w)
        \/ \E w \in Widgets, s \in SizeChoices : Resize(w, s)
        \/ \E t \in Cells : Hover(t)
        \/ Drop \/ Cancel

Spec == Init /\ [][Next]_vars

-----------------------------------------------------------------------------
TypeOK == /\ mode \in {"idle", "drag"}
          /\ dragged \in Widgets \cup {NoWidget}
          /\ (mode = "drag") <=> (dragged # NoWidget)

LayoutOK(P) == /\ \A w \in Placed(P) : Fits(P[w], size[w])
               /\ \A v, w \in Placed(P) : v # w => Rect(P[v], size[v]) \cap Rect(P[w], size[w]) = {}

InBoundsNoOverlap == LayoutOK(pos)
PreviewOK         == mode = "drag" => LayoutOK(preview)
PreviewNoLoss     == mode = "drag" => Placed(preview) = Placed(pos)
GhostIsDragged    == mode = "drag" => preview[dragged] = ghost
ReflowStable      == mode = "drag" =>
                       \A w \in Placed(pos) \ {dragged} :
                         Rect(pos[w], size[w]) \cap Rect(ghost, size[dragged]) = {} => preview[w] = pos[w]

DropKeepsWidgets == [][mode = "drag" /\ mode' = "idle" => Placed(pos') = Placed(pos)]_vars
=============================================================================
