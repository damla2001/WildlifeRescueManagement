
package org.example

import java.io.File
import java.util.Properties
import scala.jdk.javaapi.CollectionConverters

object DataStorage {

    private val folder = File("data_save")

    // Saving facilities to a text file
    fun saveFacilities(facilities: List<Facility>) {
        folder.mkdirs()

        val file = File(folder, "facilities.txt")

        file.writeText(
            facilities.joinToString("\n") { facility ->
                listOf(
                    facility.facilityId.toString(),
                    facility.name,
                    facility.location,
                    facility.capacity.toString(),
                    facility.suitableSpecies.joinToString(";"),
                    facility.available.toString(),
                    facility.availableFacilities.joinToString(";"),
                    facility.currentAnimals.toString(),

                    // Save enclosure type and physical space for resource matching
                    facility.enclosureType,
                    facility.space.toString()

                ).joinToString("|")
            }
        )
    }

    // Loading facilities from a text file
    fun loadFacilities(): MutableList<Facility> {

        val file = File(folder, "facilities.txt")

        if (!file.exists()) {
            return mutableListOf()
        }

        val facilities = mutableListOf<Facility>()

        file.forEachLine { line ->

            val parts = line.split("|")

            val facility = Facility(
                facilityId = parts[0].toInt(),
                name = parts[1],
                location = parts[2],
                capacity = parts[3].toInt(),
                suitableSpecies = parts[4].split(";"),
                available = parts[5].toBoolean(),
                availableFacilities = parts[6].split(";")
                    .filter { it.isNotEmpty() },

                // Load enclosure type and physical space for resource matching
                enclosureType = parts.getOrNull(8) ?: "",
                space = parts.getOrNull(9)?.toDoubleOrNull() ?: 0.0
            )

            facility.currentAnimals = parts[7].toInt()
            facilities.add(facility)
        }

        return facilities
    }

    // Saving equipment to a text file
    fun saveEquipment(equipments: List<Equipment>) {
        folder.mkdirs()

        val file = File(folder, "equipment.txt")

        file.writeText(
            equipments.joinToString("\n") { equipment ->
                listOf(
                    equipment.equipmentId.toString(),
                    equipment.equipmentType,
                    equipment.quantity.toString(),
                    equipment.location,
                    equipment.available.toString()

                ).joinToString("|")
            }
        )
    }

    // Loading equipment from a text file
    fun loadEquipment(): MutableList<Equipment> {

        val file = File(folder, "equipment.txt")

        if (!file.exists()) {
            return mutableListOf()
        }

        val equipments = mutableListOf<Equipment>()

        file.forEachLine { line ->

            val parts = line.split("|")

            val equipment = Equipment(
                equipmentId = parts[0].toInt(),
                equipmentType = parts[1],
                quantity = parts[2].toInt(),
                location = parts[3],
                available = parts[4].toBoolean()
            )

            equipments.add(equipment)
        }

        return equipments
    }

    // Saving staff details and working hours to a text file
    fun saveStaff(staffList: List<Staff>) {
        folder.mkdirs()

        val file = File(folder, "staff.txt")

        file.writeText(
            staffList.joinToString("\n") { staff ->
                listOf(
                    staff.staffId.toString(),
                    staff.name,
                    staff.role,
                    staff.qualifications.joinToString(";"),
                    staff.available.toString(),

                    // Save staff working hours for care plan scheduling
                    staff.startTime.toString(),
                    staff.endTime.toString()

                ).joinToString("|")
            }
        )
    }

    // Loading staff details and working hours from a text file
    fun loadStaff(): MutableList<Staff> {

        val file = File(folder, "staff.txt")

        if (!file.exists()) {
            return mutableListOf()
        }

        val staffList = mutableListOf<Staff>()

        file.forEachLine { line ->

            val parts = line.split("|")

            val staff = Staff(
                staffId = parts[0].toInt(),
                name = parts[1],
                role = parts[2],
                qualifications = parts[3].split(";"),
                available = parts[4].toBoolean(),

                // Load working hours and support older staff records
                startTime = parts.getOrNull(5)?.toIntOrNull() ?: 540,
                endTime = parts.getOrNull(6)?.toIntOrNull() ?: 1020
            )

            staffList.add(staff)
        }

        return staffList
    }

    // Save care activity requirements to a text file
    fun saveCareActivities(activities: List<CareActivity>) {

        folder.mkdirs()

        val file = File(folder, "care_activities.txt")

        file.writeText(
            activities.joinToString("\n") { activity ->

                listOf(
                    activity.id().toString(),
                    activity.animalId().toString(),
                    activity.name(),
                    activity.duration().toString(),
                    activity.earliestStart().toString(),
                    activity.latestFinish().toString(),
                    activity.requiredSkill(),
                    activity.requiredFacility(),

                    CollectionConverters
                        .asJava(activity.requiredEquipment())
                        .joinToString(";"),

                    CollectionConverters
                        .asJava(activity.dependencies())
                        .joinToString(";"),

                    activity.minimumGap().toString()

                ).joinToString("|")
            }
        )
    }

    // Load saved care activities from the text file
    fun loadCareActivities(): MutableList<CareActivity> {

        val file = File(folder, "care_activities.txt")
        val activities = mutableListOf<CareActivity>()

        if (!file.exists()) {
            return activities
        }

        file.forEachLine { line ->

            val parts = line.split("|")

            if (parts.size == 11) {

                val requiredEquipment = parts[8]
                    .split(";")
                    .filter { it.isNotBlank() }
                    .toSet()

                val dependencies = parts[9]
                    .split(";")
                    .mapNotNull { it.toIntOrNull() }
                    .toSet()

                val activity = CareActivity(
                    parts[0].toInt(),
                    parts[1].toInt(),
                    parts[2],
                    parts[3].toInt(),
                    parts[4].toInt(),
                    parts[5].toInt(),
                    parts[6],
                    parts[7],
                    CollectionConverters.asScala(requiredEquipment).toSet(),
                    CollectionConverters.asScala(dependencies).toSet(),
                    parts[10].toInt()
                )

                activities.add(activity)
            }
        }

        return activities
    }

    // RESOURCE MATCHING PERSISTENCE

    // Save the last resource matching requirements
    fun saveMatchingRequirements(values: List<String>) {

        require(values.size == 5) {
            "Five resource matching fields are required."
        }

        folder.mkdirs()

        val properties = Properties()

        values.forEachIndexed { index, value ->
            properties.setProperty("field$index", value)
        }

        val file = File(folder, "resource_matching.txt")

        file.outputStream().use {
            properties.store(it, "Resource matching requirements")
        }
    }

    // Load previously saved resource matching requirements
    fun loadMatchingRequirements(): List<String> {

        val file = File(folder, "resource_matching.txt")

        if (!file.exists()) {
            return emptyList()
        }

        val properties = Properties()

        file.inputStream().use {
            properties.load(it)
        }

        return (0..4).map {
            properties.getProperty("field$it", "")
        }
    }

    // Remove saved requirements when the user clears the form
    fun clearMatchingRequirements() {

        val file = File(folder, "resource_matching.txt")

        if (file.exists()) {
            file.delete()
        }
    }
    // Save the next available animal ID
    fun saveNextAnimalId(nextId: Int) {
        require(nextId > 0) {
            "Animal ID must be greater than zero."
        }

        folder.mkdirs()

        val file = File(folder, "next_animal_id.txt")
        file.writeText(nextId.toString())
    }

    // Load the next available animal ID
    fun loadNextAnimalId(): Int {
        val file = File(folder, "next_animal_id.txt")

        if (!file.exists()) {
            return 1
        }

        val nextId = file.readText().trim().toInt()

        require(nextId > 0) {
            "Invalid saved animal ID."
        }

        return nextId
    }
}
