package co.tusome.cbe.platform

/** Avoids pulling in kotlinx-datetime for one timestamp — trivial expect/actual instead. */
expect fun currentTimeMillis(): Long
