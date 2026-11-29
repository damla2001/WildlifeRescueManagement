
package org.example

class AnimalAdmissionManager {

    private val registeredAnimals = mutableMapOf<Int, Animal>()
    private val rescueCases = mutableMapOf<String, RescueCase>()
    private val allocations = mutableMapOf<Int, Allocation>()

    // Register an animal, ensuring its ID is unique
    fun registerAnimal(animal: Animal) {
        require(animal.id !in registeredAnimals) {
            "An animal with this ID is already registered"
        }

        registeredAnimals[animal.id] = animal
        println("Animal registered successfully")
    }

    // Register a rescue case
    fun registerRescueCase(rescueCase: RescueCase) {
        require(rescueCase.caseReference !in rescueCases) {
            "Rescue case already exists"
        }

        rescueCases[rescueCase.caseReference] = rescueCase
    }

    // Link a registered animal to a rescue case
    fun linkAnimalToRescueCase(
        animalId: Int,
        caseReference: String
    ) {
        val animal = registeredAnimals[animalId]
            ?: throw IllegalArgumentException("Animal not found")

        val rescueCase = rescueCases[caseReference]
            ?: throw IllegalArgumentException("Rescue case not found")

        require(rescueCase.animals.none { it.id == animalId }) {
            "Animal is already linked to this rescue case"
        }

        rescueCase.addAnimal(animal)
        println("Animal linked to rescue case successfully")
    }

    // Allocate an animal to a suitable facility
    fun allocateAnimal(
        allocationId: Int,
        animalId: Int,
        facility: Facility,
        allocationDate: String
    ): Allocation {
        val animal = registeredAnimals[animalId]
            ?: throw IllegalArgumentException("Animal not found")

        require(allocationId !in allocations) {
            "Allocation ID already exists"
        }

        require(allocations.values.none {
            it.active && it.animal.id == animalId
        }) {
            "Animal already has an active allocation"
        }

        val allocation = Allocation(
            allocationId,
            animal,
            facility,
            allocationDate,
            true
        )

        allocations[allocationId] = allocation
        println("Animal allocated successfully")

        return allocation
    }

    /** Restore allocation history without increasing already persisted facility occupancy. */
    internal fun restoreAllocation(
        allocationId: Int, animalId: Int, facility: Facility,
        allocationDate: String, active: Boolean
    ) {
        val animal = registeredAnimals[animalId]
            ?: throw IllegalArgumentException("Animal not found")
        require(allocationId !in allocations) { "Allocation ID already exists" }
        require(!active || allocations.values.none { it.active && it.animal.id == animalId }) {
            "Animal already has an active allocation"
        }
        allocations[allocationId] = Allocation.fromStorage(
            allocationId, animal, facility, allocationDate, active
        )
    }

    // Cancel an existing allocation
    fun cancelAllocation(allocationId: Int) {
        val allocation = allocations[allocationId]
            ?: throw IllegalArgumentException("Allocation not found")

        allocation.cancelAllocation()
    }

    // Validate a rescue case before deletion
    fun validateRescueCaseDeletion(caseReference: String) {
        val rescueCase = rescueCases[caseReference]
            ?: throw IllegalArgumentException("Rescue case not found")

        val animalIds = rescueCase.animals.map { it.id }.toSet()

        require(allocations.values.none { it.animal.id in animalIds }) {
            "Cannot delete a rescue case with allocation history."
        }

        require(rescueCases.values.none { otherCase ->
            otherCase.caseReference != caseReference &&
                    otherCase.animals.any { it.id in animalIds }
        }) {
            "Animals are linked to another rescue case."
        }

        require(registeredAnimals.values.none {
            it.id !in animalIds &&
                    it.rehabilitationCaseReference == caseReference
        }) {
            "This rescue case is referenced by another animal."
        }
    }

    // Delete a rescue case and its linked animal records
    fun deleteRescueCase(caseReference: String) {

        // Validate the case before removing records
        validateRescueCaseDeletion(caseReference)

        val rescueCase = rescueCases[caseReference]
            ?: throw IllegalArgumentException("Rescue case not found")

        val animalIds = rescueCase.animals.map { it.id }

        // Remove the linked animal records
        animalIds.forEach { animalId ->
            registeredAnimals.remove(animalId)
        }

        // Remove the rescue case
        rescueCases.remove(caseReference)
    }

    // Get all registered animals
    fun getRegisteredAnimals(): List<Animal> {
        return registeredAnimals.values.toList()
    }

    // Get all allocations
    fun getAllocations(): List<Allocation> {
        return allocations.values.toList()
    }

    // Update the rehabilitation status of a registered animal
    fun updateRehabilitationStatus(
        animalId: Int,
        newStatus: String
    ) {
        val animal = registeredAnimals[animalId]
            ?: throw IllegalArgumentException("Animal not found")

        require(newStatus.isNotBlank()) {
            "Rehabilitation status cannot be empty"
        }

        animal.rehabilitationStatus = newStatus.trim()
    }
    // Assign an animal to a rehabilitation case
    fun assignToRehabilitationCase(
        animalId: Int,
        caseReference: String
    ) {
        val animal = registeredAnimals[animalId]
            ?: throw IllegalArgumentException("Animal not found")

        val matchedCase = rescueCases.entries.firstOrNull {
            it.key.equals(caseReference.trim(), ignoreCase = true)
        } ?: throw IllegalArgumentException("Rehabilitation case not found")

        val rescueCase = matchedCase.value
        require(rescueCase.animals.any { it.id == animalId }) {
            "Animal must be linked to this rescue case first"
        }

        animal.rehabilitationCaseReference = matchedCase.key    }

    // Record the resources required by an animal
    fun recordResourceRequirements(
        animalId: Int,
        requirements: String
    ) {
        val animal = registeredAnimals[animalId]
            ?: throw IllegalArgumentException("Animal not found")

        require(requirements.isNotBlank()) {
            "Resource requirements cannot be empty"
        }

        animal.resourceRequirements = requirements.trim()
    }
}
