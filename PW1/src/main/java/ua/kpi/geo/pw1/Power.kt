package ua.kpi.geo.pw1

// Навчальна модель водяного контуру. Втрати враховано сталим ККД.
fun power(hot: Double, cold: Double, flow: Double): Double? {
    if (hot !in 1.0..300.0 || cold !in 0.0..250.0 || hot <= cold ||
        flow !in 0.01..1000.0) return null
    return 4.18 * flow * (hot - cold) * 0.12
}
