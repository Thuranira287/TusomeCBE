package co.tusome.cbe.platform

/**
 * Saves a text file (CSV export of a generated Scheme of Work) somewhere the teacher
 * can find and open/share it. Each platform's "somewhere sensible" differs enough
 * (Android needs MediaStore/SAF for a modern Downloads-folder save, iOS needs a share
 * sheet, Desktop can just write to disk) that this is expect/actual rather than one
 * shared implementation. Returns a human-readable location string for the UI to show
 * ("Saved to Downloads/scheme.csv"), or null on failure.
 */
expect suspend fun saveTextFile(filename: String, content: String): String?
