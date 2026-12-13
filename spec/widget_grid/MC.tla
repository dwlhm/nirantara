---- MODULE MC ----
EXTENDS WidgetGrid
MCOrder       == <<"note", "music", "clock">>
MCInitSize    == [w \in {"note", "music", "clock"} |-> IF w = "note" THEN <<2, 2>> ELSE IF w = "music" THEN <<2, 1>> ELSE <<1, 1>>]
MCSizeChoices == {<<1, 1>>, <<2, 1>>, <<2, 2>>, <<4, 1>>}
====
