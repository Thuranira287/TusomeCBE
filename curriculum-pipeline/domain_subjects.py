# Mirrors android-app/.../domain/model/SeniorSchoolPathway.kt's pathwaySubjects names.
# Used by sync.py's identify_pdf_subject() to match a downloaded PDF's own header text
# against a known subject name. If you add/rename a subject in the Kotlin file, update
# this list too — there is no codegen link between the two yet (see ARCHITECTURE.md).
KNOWN_SENIOR_SCHOOL_SUBJECTS = [
    "Physics", "Chemistry", "Biology", "Advanced Mathematics", "Computer Studies",
    "Power Mechanics", "Wood Technology", "Media Technology", "Marine and Fisheries Technology",
    "History and Citizenship", "Geography", "Business Studies", "Literature in English",
    "CRE", "IRE", "HRE", "French", "German", "Mandarin Chinese", "Arabic",
    "Indigenous Language", "Sports and Recreation", "Sports Coaching and Officiating",
    "Sports Management", "Music and Dance", "Theatre and Film", "Fine Art",
    "Photography", "Crafts",
    # Compulsory core — also identifiable from PDF content even though pathway=null
    "English", "Kiswahili", "Physical Education", "Community Service Learning",
    "Information and Communication Technology",
]
