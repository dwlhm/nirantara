; Current code, WaveAlphabetScrollbar.kt calculateVerticalDisplacement:
;   if (deltaY == 0) 0 else sign(deltaY) * maxSpreadPx * waveFactor
; with maxSpreadPx = 0.2 h (DEFAULT_VERTICAL_SPREAD_FACTOR) and waveFactor = exp(-0.5 (d/sigma)^2) * progress.
; Near the finger (|d| <= 0.001 h, sigma = 130dp >> h) the Gaussian is > 0.99, so waveFactor >= 0.99 at full progress.
; Claim to refute: two finger positions 0.002 h apart move a letter by less than 0.3 h.
(set-option :produce-models true)
(define-const spread Real 0.2)
(declare-const d1 Real)
(declare-const d2 Real)
(declare-const wf1 Real)
(declare-const wf2 Real)
(define-fun shift ((d Real) (wf Real)) Real
  (ite (> d 0.0) (* spread wf) (ite (< d 0.0) (- (* spread wf)) 0.0)))
(assert (and (<= (- 0.001) d1) (<= d1 0.001) (<= (- 0.001) d2) (<= d2 0.001)))
(assert (and (>= wf1 0.99) (<= wf1 1.0) (>= wf2 0.99) (<= wf2 1.0)))
(assert (>= (- (shift d2 wf2) (shift d1 wf1)) 0.39))
(check-sat)
(get-model)
