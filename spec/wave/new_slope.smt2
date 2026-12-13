; g'(u) = K (1 - u^2)(1 - 5u^2). Negated claim: some u in [-1, 1] has g'(u) < -0.8K or g'(u) > K.
(define-const K Real 1.5)
(declare-const u Real)
(define-fun dg ((u Real)) Real (* K (- 1.0 (* u u)) (- 1.0 (* 5.0 u u))))
(assert (and (<= (- 1.0) u) (<= u 1.0)))
(assert (or (< (dg u) (* (- 0.8) K)) (> (dg u) K)))
(check-sat)
