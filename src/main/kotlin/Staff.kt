package org.example

class Staff(
    val staffId: Int,
    val name: String,
    val role: String,
    val qualifications: List<String>,
    var available: Boolean,

    // to store staff working hours as minutes from midnight
    val startTime: Int = 540,
    val endTime: Int = 1020,
) {
    // validate staff working hours
    init {
        require(startTime >=0){
            "Start time cannot be negative"
        }

        require(endTime <=1440){
            "End time cannot exeeec 24 hours."
        }

        require(startTime <= endTime){
            "Start time must be before the end time."
        }
    }
}

