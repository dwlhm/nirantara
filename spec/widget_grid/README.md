# Widget grid (TLA+)

Model of the 2D widget grid from `docs/design/components/WidgetFrame.md`: add, remove, resize,
drag (ghost on the nearest valid slot, live reflow of the others), drop and cancel.

Invariants: `TypeOK`, `InBoundsNoOverlap`, `PreviewOK`, `PreviewNoLoss`, `GhostIsDragged`,
`ReflowStable`. Property: `DropKeepsWidgets`.

Run from the repository root (the `#policy` devshell provides `tlc`):

    cd spec/widget_grid && tlc -deadlock -workers auto MC.tla

Last result (4×4 grid, 3 widgets, sizes 1×1/2×1/2×2/4×1): no error, 1,664,776 distinct states,
depth 21, about 11 minutes. Mutants that skip the reflow or re-place every widget violate
`PreviewOK` and `ReflowStable` respectively.
