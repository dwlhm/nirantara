; Drawn centre of letter i: y_i = i + spread * G((i - t) / R), finger at t, cell height 1.
; Adjacent letters: u and u + 1/R. Gap = 1 + spread * (G(u + 1/R) - G(u)).
; Negated claim: for some u the gap drops below 1 - 0.8 K spread / R.
(define-const K Real 1.5)
(define-const spread Real 1.0)
(define-const R Real 3.5)
(define-fun G ((u Real)) Real
  (ite (and (< (- 1.0) u) (< u 1.0)) (* K u (- 1.0 (* u u)) (- 1.0 (* u u))) 0.0))
(declare-const u Real)
(assert (< (+ 1.0 (* spread (- (G (+ u (/ 1.0 R))) (G u))))
           (- 1.0 (/ (* 0.8 K spread) R))))
(check-sat)
