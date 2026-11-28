package org.example

import scala.jdk.javaapi.CollectionConverters

fun main() {

    val generator = CarePlanGenerator()

    // Create sample animal data
    val animals = listOf(
        CareAnimal(1, "Fox", "Feeding", "Medical Kit")
    )

    // Create a staff member with suitable qualifications
    val staff = listOf(
        CareStaff(
            1,
            "Emma",
            CollectionConverters.asScala(
                setOf("Animal care", "Feeding")
            ).toSet(),
            true,
            540,
            1020
        )
    )

    // Create a suitable facility
    val facilities = listOf(
        CareFacility(
            1,
            "Enclosure A",
            CollectionConverters.asScala(
                setOf("Fox")
            ).toSet(),
            CollectionConverters.asScala(
                setOf("Feeding Area")
            ).toSet(),
            true
        )
    )

    // Create available equipment
    val equipment = listOf(
        CareEquipment(1, "Medical Kit", 1, true)
    )

    // Create an activity with scheduling requirements
    val activity = CareActivity(
        1,
        1,
        "Feeding",
        30,
        540,
        600,
        "Feeding",
        "Feeding Area",
        CollectionConverters.asScala(
            setOf("Medical Kit")
        ).toSet(),
        CollectionConverters.asScala(
            emptySet<Int>()
        ).toSet(),
        0
    )

    // Generate a care plan using the sample data
    val result = generator.generate(
        CollectionConverters.asScala(animals).toList(),
        CollectionConverters.asScala(listOf(activity)).toList(),
        CollectionConverters.asScala(staff).toList(),
        CollectionConverters.asScala(facilities).toList(),
        CollectionConverters.asScala(equipment).toList()
    )

    val scheduled = CollectionConverters.asJava(result.scheduled())
    val unscheduled = CollectionConverters.asJava(result.unscheduled())

    // Display the test results
    println("CARE PLAN TEST")
    println("Scheduled activities: ${scheduled.size}")
    println("Unscheduled activities: ${unscheduled.size}")

    scheduled.forEach {
        println("Activity: ${it.activity().name()}")
        println("Staff: ${it.staff().name()}")
        println("Facility: ${it.facility().name()}")
        println("Start time: ${it.startTime()}")
        println("End time: ${it.endTime()}")
    }

    // Verify that the activity was scheduled correctly
    check(scheduled.size == 1)
    check(unscheduled.isEmpty())
    check(scheduled.first().startTime() == 540)
    check(scheduled.first().endTime() == 570)

    println("TEST PASSED")

    // Test scheduling when no staff members are available
    val unavailableResult = generator.generate(
        CollectionConverters.asScala(animals).toList(),
        CollectionConverters.asScala(listOf(activity)).toList(),
        CollectionConverters.asScala(emptyList<CareStaff>()).toList(),
        CollectionConverters.asScala(facilities).toList(),
        CollectionConverters.asScala(equipment).toList()
    )

    check(unavailableResult.scheduled().isEmpty())
    check(unavailableResult.unscheduled().size() == 1)

    println("UNAVAILABLE STAFF TEST PASSED")
    // Test overlapping activities
    val secondActivity = CareActivity(
        2, 1, "Second Feeding",
        30, 540, 600,
        "Feeding", "Feeding Area",
        CollectionConverters.asScala(
            setOf("Medical Kit")
        ).toSet(),
        CollectionConverters.asScala(
            emptySet<Int>()
        ).toSet(),
        0
    )

    val conflictResult = generator.generate(
        CollectionConverters.asScala(animals).toList(),
        CollectionConverters.asScala(
            listOf(activity, secondActivity)
        ).toList(),
        CollectionConverters.asScala(staff).toList(),
        CollectionConverters.asScala(facilities).toList(),
        CollectionConverters.asScala(equipment).toList()
    )

    val conflictSchedule =
        CollectionConverters.asJava(conflictResult.scheduled())

    check(conflictSchedule.size == 2)
    check(conflictSchedule[0].endTime() <=
            conflictSchedule[1].startTime())

    println("RESOURCE CONFLICT TEST PASSED")

// Test activity dependencies and minimum waiting time
    val dependentActivity = CareActivity(
        3, 1, "Follow-up Feeding",
        15, 540, 660,
        "Feeding", "Feeding Area",
        CollectionConverters.asScala(
            setOf("Medical Kit")
        ).toSet(),
        CollectionConverters.asScala(
            setOf(1)
        ).toSet(),
        15
    )

    val dependencyResult = generator.generate(
        CollectionConverters.asScala(animals).toList(),
        CollectionConverters.asScala(
            listOf(dependentActivity, activity)
        ).toList(),
        CollectionConverters.asScala(staff).toList(),
        CollectionConverters.asScala(facilities).toList(),
        CollectionConverters.asScala(equipment).toList()
    )

    val dependencySchedule =
        CollectionConverters.asJava(dependencyResult.scheduled())

    check(dependencySchedule.size == 2)
    check(dependencySchedule[0].activity().id() == 1)
    check(dependencySchedule[1].startTime() >=
            dependencySchedule[0].endTime() + 15)

    println("DEPENDENCY AND MINIMUM GAP TEST PASSED")

// Test missing equipment
    val missingEquipmentResult = generator.generate(
        CollectionConverters.asScala(animals).toList(),
        CollectionConverters.asScala(listOf(activity)).toList(),
        CollectionConverters.asScala(staff).toList(),
        CollectionConverters.asScala(facilities).toList(),
        CollectionConverters.asScala(
            emptyList<CareEquipment>()
        ).toList()
    )

    check(missingEquipmentResult.scheduled().isEmpty())
    check(missingEquipmentResult.unscheduled().size() == 1)

    println("MISSING EQUIPMENT TEST PASSED")

    println("ALL CARE PLAN TESTS PASSED")
    // Test loading saved care activities
    val savedActivities = DataStorage.loadCareActivities()

    if (savedActivities.isEmpty()) {
        println("No saved care activities available for testing.")
        return
    }

    savedActivities.forEach { activity ->
        println("Activity ID: ${activity.id()}")
        println("Animal ID: ${activity.animalId()}")
        println("Activity Name: ${activity.name()}")
        println("Duration: ${activity.duration()}")
    }

    println("CARE ACTIVITY LOADING TEST PASSED")
}