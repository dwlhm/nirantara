; New falloff w(u) = (1 - u^2)^2 and lens g(u) = K u (1 - u^2)^2, defined as 0 for |u| >= 1.
; Negated claim: one of them is non-zero at u = 1 or u = -1.
(define-const K Real 1.5)
(define-fun w ((u Real)) Real (* (- 1.0 (* u u)) (- 1.0 (* u u))))
(define-fun g ((u Real)) Real (* K u (- 1.0 (* u u)) (- 1.0 (* u u))))
(assert (or (not (= (w 1.0) 0.0)) (not (= (w (- 1.0)) 0.0))
            (not (= (g 1.0) 0.0)) (not (= (g (- 1.0)) 0.0))))
(check-sat)
