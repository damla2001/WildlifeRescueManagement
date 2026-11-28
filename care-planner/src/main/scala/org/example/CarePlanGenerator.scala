package org.example

class CarePlanGenerator {

  // Check whether two activities overlap
  def overlaps(
                start1: Int,
                end1: Int,
                start2: Int,
                end2: Int
              ): Boolean = {
    start1 < end2 && start2 < end1
  }

  // Check staff qualifications and working hours
  def isStaffSuitable(
                       staff: CareStaff,
                       activity: CareActivity,
                       start: Int,
                       end: Int
                     ): Boolean = {
    staff.available &&
      staff.qualifications.exists(
        _.equalsIgnoreCase(activity.requiredSkill)
      ) &&
      start >= staff.startTime &&
      end <= staff.endTime
  }

  // Check facility availability and suitability
  def isFacilitySuitable(
                          facility: CareFacility,
                          animal: CareAnimal,
                          activity: CareActivity
                        ): Boolean = {
    facility.available &&
      facility.suitableSpecies.exists(
        _.equalsIgnoreCase(animal.species)
      ) &&
      facility.features.exists(
        _.equalsIgnoreCase(activity.requiredFacility)
      )
  }

  // Check whether the activity fits its permitted time window
  def isTimeValid(
                   activity: CareActivity,
                   start: Int
                 ): Boolean = {
    activity.duration > 0 &&
      start >= activity.earliestStart &&
      start + activity.duration <= activity.latestFinish
  }

  // Check whether required previous activities have finished
  def dependenciesSatisfied(
                             activity: CareActivity,
                             scheduled: List[ScheduledActivity],
                             start: Int
                           ): Boolean = {
    activity.dependencies.forall { dependencyId =>
      scheduled.exists { previous =>
        previous.activity.id == dependencyId &&
          previous.endTime + activity.minimumGap <= start
      }
    }
  }

  // Prevent overlapping activities involving the same resources or animal
  def hasConflict(
                   activity: CareActivity,
                   staff: CareStaff,
                   facility: CareFacility,
                   scheduled: List[ScheduledActivity],
                   start: Int,
                   end: Int
                 ): Boolean = {
    scheduled.exists { existing =>
      overlaps(start, end, existing.startTime, existing.endTime) &&
        (
          existing.staff.id == staff.id ||
            existing.facility.id == facility.id ||
            existing.activity.animalId == activity.animalId
          )
    }
  }

  // Check whether equipment is available for the requested activity
  def isEquipmentSuitable(
                           equipment: CareEquipment,
                           requiredType: String
                         ): Boolean = {
    equipment.available &&
      equipment.quantity > 0 &&
      equipment.equipmentType.equalsIgnoreCase(requiredType)
  }

  // Check whether enough equipment is available during the activity
  def isEquipmentFree(
                       equipment: CareEquipment,
                       scheduled: List[ScheduledActivity],
                       start: Int,
                       end: Int
                     ): Boolean = {
    val overlappingActivities = scheduled.filter { existing =>
      overlaps(start, end, existing.startTime, existing.endTime)
    }

    val equipmentInUse = overlappingActivities.flatMap { existing =>
      existing.equipment
    }.count(_.id == equipment.id)

    equipment.available && equipmentInUse < equipment.quantity
  }

  // Find possible starting times within the activity's time window
  def possibleStartTimes(activity: CareActivity): List[Int] = {
    if (
      activity.duration <= 0 ||
        activity.earliestStart < 0 ||
        activity.latestFinish > 1440 ||
        activity.minimumGap < 0 ||
        activity.earliestStart + activity.duration > activity.latestFinish
    ) {
      List.empty[Int]
    } else {
      (activity.earliestStart to
        (activity.latestFinish - activity.duration)).toList
    }
  }

  // Find available equipment for all required equipment types
  def selectEquipment(
                       activity: CareActivity,
                       equipment: List[CareEquipment],
                       scheduled: List[ScheduledActivity],
                       start: Int,
                       end: Int
                     ): Option[List[CareEquipment]] = {

    val selected = activity.requiredEquipment.toList
      .map { requiredType =>
        equipment.find { item =>
          isEquipmentSuitable(item, requiredType) &&
            isEquipmentFree(item, scheduled, start, end)
        }
      }

    // Return equipment only when all requirements are satisfied
    if (selected.forall(_.isDefined)) {
      Some(selected.flatten)
    } else {
      None
    }
  }

  // Generate a care plan using the available resources
  def generate(
                animals: List[CareAnimal],
                activities: List[CareActivity],
                staff: List[CareStaff],
                facilities: List[CareFacility],
                equipment: List[CareEquipment]
              ): CarePlanResult = {

    // Prioritise activities with earlier deadlines
    val pending = activities.sortBy(_.latestFinish)

    // Initialise an empty care plan
    val initialResult = CarePlanResult(
      List.empty[ScheduledActivity],
      List.empty[UnscheduledActivity]
    )

    // Find the next activity whose dependencies are satisfied
    def nextActivity(
                      remaining: List[CareActivity],
                      result: CarePlanResult
                    ): Option[CareActivity] = {
      val completedIds = result.scheduled.map(_.activity.id).toSet

      remaining.find { activity =>
        activity.dependencies.subsetOf(completedIds)
      }
    }

    // Find a suitable schedule for a single activity
    def scheduleActivity(
                          activity: CareActivity,
                          scheduled: List[ScheduledActivity]
                        ): Option[ScheduledActivity] = {

      val candidates = for {
        animal <- animals.filter(_.id == activity.animalId)

        start <- possibleStartTimes(activity)
        end = start + activity.duration

        if dependenciesSatisfied(activity, scheduled, start)

        employee <- staff
        if isStaffSuitable(employee, activity, start, end)

        facility <- facilities
        if isFacilitySuitable(facility, animal, activity)

        if !hasConflict(
          activity, employee, facility, scheduled, start, end
        )

        selectedEquipment <- selectEquipment(
          activity, equipment, scheduled, start, end
        ).toList

      } yield ScheduledActivity(
        activity,
        employee,
        facility,
        selectedEquipment,
        start,
        end
      )

      candidates.headOption
    }

    // Process the remaining activities recursively
    def processActivities(
                           remaining: List[CareActivity],
                           result: CarePlanResult
                         ): CarePlanResult = {

      if (remaining.isEmpty) {
        result
      } else {
        nextActivity(remaining, result) match {

          case Some(activity) =>

            val updatedResult =
              scheduleActivity(activity, result.scheduled) match {

                case Some(scheduledActivity) =>
                  result.copy(
                    scheduled = result.scheduled :+ scheduledActivity
                  )

                case None =>
                // Record activities that could not be scheduled
              result.copy(
              unscheduled = result.unscheduled :+ UnscheduledActivity(
              activity,
              "No suitable time or resources available."
              )
              )
              }

            val remainingActivities =
              remaining.filterNot(_.id == activity.id)

            processActivities(remainingActivities, updatedResult)

          case None =>
            // Mark activities with unresolved dependencies
            result.copy(
              unscheduled = result.unscheduled ++ remaining.map { activity =>
                UnscheduledActivity(
                  activity,
                  "Activity dependencies could not be satisfied."
                )
              }
            )
        }
      }
    }

    processActivities(pending, initialResult)
  }
}