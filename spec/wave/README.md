# Wave rail: SMT proofs (z3)

Units: one letter cell is `h = 1`. `u = (letter centre − finger) / R`.

| File | Claim | Expected |
|---|---|---|
| `old_vertical_jump.smt2` | Current `calculateVerticalDisplacement` (`sign(Δy) · spread · waveFactor`) jumps by almost `2 · spread` when the finger crosses a letter centre | `sat` (counterexample) |
| `new_boundary.smt2` | New falloff `w(u) = (1 − u²)²` and lens `g(u) = K·u·(1 − u²)²` are 0 at `|u| = 1`, so the piecewise definition (0 outside) is continuous | `unsat` |
| `new_slope.smt2` | `−0.8K ≤ g'(u) ≤ K` on `[−1, 1]`: the lens is Lipschitz with constant `K`, so no letter moves faster than `K·spread/R` per unit of finger travel | `unsat` |
| `new_order.smt2` | For every finger position, adjacent drawn letters stay at least `1 − 0.8·K·spread/R` apart (K = 1.5, spread = 1, R = 3.5): letters never cross or touch | `unsat` |

`unsat` means the negated claim has no solution, i.e. the claim holds for all reals.
Run from the repository root (the `#policy` devshell provides `z3`):

    for f in spec/wave/*.smt2; do echo "$f: $(z3 "$f" | head -1)"; done
