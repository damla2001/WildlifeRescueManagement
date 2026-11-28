package org.example

import scala.jdk.javaapi.CollectionConverters

class CarePlanService {

    private val generator = CarePlanGenerator()

    // Convert Kotlin animal data into the Scala care model
    private fun convertAnimal(animal: Animal): CareAnimal {
        return CareAnimal(
            animal.id,
            animal.species,
            animal.careRequirements,
            animal.resourceRequirements
        )
    }

    // Convert staff data including qualifications and working hours
    private fun convertStaff(staff: Staff): CareStaff {
        return CareStaff(
            staff.staffId,
            staff.name,
            CollectionConverters.asScala(
                staff.qualifications.toSet()
            ).toSet(),
            staff.available,
            staff.startTime,
            staff.endTime
        )
    }

    // Convert facility data into the Scala care model
    private fun convertFacility(facility: Facility): CareFacility {
        return CareFacility(
            facility.facilityId,
            facility.name,
            CollectionConverters.asScala(
                facility.suitableSpecies.toSet()
            ).toSet(),
            CollectionConverters.asScala(
                facility.availableFacilities.toSet()
            ).toSet(),
            facility.available
        )
    }

    // Convert equipment data including available quantity
    private fun convertEquipment(equipment: Equipment): CareEquipment {
        return CareEquipment(
            equipment.equipmentId,
            equipment.equipmentType,
            equipment.quantity,
            equipment.available
        )
    }

    // Generate a care plan using the application's existing data
    fun generateCarePlan(
        animals: List<Animal>,
        activities: List<CareActivity>,
        staff: List<Staff>,
        facilities: List<Facility>,
        equipment: List<Equipment>
    ): CarePlanResult {

        val scalaAnimals = CollectionConverters.asScala(
            animals.map { convertAnimal(it) }
        ).toList()

        val scalaActivities = CollectionConverters.asScala(
            activities
        ).toList()

        val scalaStaff = CollectionConverters.asScala(
            staff.map { convertStaff(it) }
        ).toList()

        val scalaFacilities = CollectionConverters.asScala(
            facilities.map { convertFacility(it) }
        ).toList()

        val scalaEquipment = CollectionConverters.asScala(
            equipment.map { convertEquipment(it) }
        ).toList()

        return generator.generate(
            scalaAnimals,
            scalaActivities,
            scalaStaff,
            scalaFacilities,
            scalaEquipment
        )
    }
}