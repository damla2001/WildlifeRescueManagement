package org.example

import java.awt.BorderLayout
import java.awt.GridLayout
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.ResolverStyle
import javax.swing.*
import javax.swing.table.DefaultTableModel
import scala.jdk.javaapi.CollectionConverters


class RescueManagementGUI : JFrame() {

    private val animalAdmissionManager = AnimalAdmissionManager()
    private var nextAnimalId = 1

    private val facilities = DataStorage.loadFacilities()
    private val rescueCases = mutableListOf<RescueCase>()
    private val cases = mutableListOf<CaseRecord>()
    private val caseReferenceField = JTextField()
    private val rescueDateField = JTextField()
    private val locationField = JTextField()
    private val speciesField = JTextField()
    private val animalCountField = JTextField()
    private val conditionField = JTextField()
    private val assessmentField = JTextField()
    private val careField = JTextField()
    private val statusField = JTextField()
    private val notesField = JTextField()

    private data class CaseRecord(
        val reference: String,
        val date: String,
        val location: String,
        val species: String,
        val animalCount: Int,
        val condition: String,
        val assessment: String,
        val care: String,
        val status: String,
        val notes: String
    )

    private fun newTableModel(
        vararg columns: String
    ): DefaultTableModel {
        return object : DefaultTableModel(
            arrayOf(*columns), 0
        ) {
            override fun isCellEditable(
                row: Int, column: Int
            ): Boolean = false
        }
    }

    private val caseTableModel = newTableModel(
        "Case Reference", "Date", "Location",
        "Species", "Animals", "Condition", "Status",
        "Animal IDs"
    )

    private val caseTable = JTable(caseTableModel)

    private val facilityTableModel = newTableModel(
        "ID", "Name", "Location", "Capacity", "Suitable Species", "Available Facilities", "Available",

        // Display enclosure details for resource matching
        "Enclosure Type", "Physical Space (m²)"
    )

    private val facilityTable = JTable(facilityTableModel)

    private val equipmentTableModel = newTableModel(
        "Equipment ID", "Equipment Type", "Quantity", "Location", "Available"
    )

    private val equipmentTable = JTable(equipmentTableModel)

    private val staffTableModel = newTableModel(
        "Staff ID", "Name", "Role", "Qualifications", "Available", "Start Time", "End Time"
    )

    private val staffTable = JTable(staffTableModel)

    private val equipments = DataStorage.loadEquipment()
    private val staffList = DataStorage.loadStaff()

    private fun persistTaskC() {
        DataStorage.saveNextAnimalId(nextAnimalId)
        TaskCPersistence.save(rescueCases, animalAdmissionManager)
        DataStorage.saveFacilities(facilities)
    }

    private fun persistTaskCOrWarn(): Boolean = try {
        persistTaskC()
        true
    } catch (e: Exception) {
        showMessage("The change is visible, but saving failed: ${e.message}")
        false
    }

    init {
        // Restore persisted cases and animals BEFORE creating the allocation tab.
        val restoredCases = try {
            TaskCPersistence.restore(animalAdmissionManager, facilities)
        } catch (e: Exception) {
            JOptionPane.showMessageDialog(
                this, "Saved rescue data could not be loaded: ${e.message}",
                "Persistence Error", JOptionPane.ERROR_MESSAGE
            )
            throw e // Never silently overwrite an unreadable saved file.
        }
        rescueCases.addAll(restoredCases)
        cases.addAll(restoredCases.map { rescueCase ->
            CaseRecord(
                rescueCase.caseReference, rescueCase.rescueDate, rescueCase.location,
                rescueCase.animals.firstOrNull()?.species.orEmpty(),
                rescueCase.reportedAnimalCount, rescueCase.reportedCondition,
                rescueCase.initialAssessment, rescueCase.requiredCare,
                rescueCase.status, rescueCase.additionalNotes
            )
        })
        // Prevent deleted animal IDs from being reused
        val calculatedNextId = (
                animalAdmissionManager.getRegisteredAnimals()
                    .maxOfOrNull { it.id } ?: 0
                ) + 1

        nextAnimalId = maxOf(
            calculatedNextId,
            DataStorage.loadNextAnimalId()
        )

        DataStorage.saveNextAnimalId(nextAnimalId)

        refreshCaseTable()

        title = "Wildlife Rescue Management System"
        setSize(1100, 750)
        defaultCloseOperation = EXIT_ON_CLOSE
        setLocationRelativeTo(null)

        val tabs = JTabbedPane()

        tabs.addTab(
            "Animal Allocation",
            AnimalAllocationPanel(
                animalAdmissionManager,
                facilities,
                onDataChanged = ::persistTaskC
            )
        )

        tabs.addTab("Rescue Cases", createRescuePanel())
        tabs.addTab("Facilities", createFacilityPanel())
        tabs.addTab("Equipment", createEquipmentPanel())
        tabs.addTab("Staff", createStaffPanel())
        // Provide access to the resource matching interface
        tabs.addTab("Resource Matching", createResourceMatchingPanel())
        tabs.addTab("Care Plans", createCarePlansPanel())

        layout = BorderLayout()
        add(tabs, BorderLayout.CENTER)
    }


    // COMMON HELPERS

    private fun showMessage(message: String) {
        JOptionPane.showMessageDialog(this, message)
    }

    private fun confirmDeletion(message: String): Boolean {
        return JOptionPane.showConfirmDialog(
            this, message, "Confirm Deletion", JOptionPane.YES_NO_OPTION
        ) == JOptionPane.YES_OPTION
    }

    private fun addField(
        panel: JPanel, label: String, field: JTextField
    ) {
        panel.add(JLabel(label))
        panel.add(field)
    }

    private fun buttons(vararg items: JButton): JPanel {
        val panel = JPanel(GridLayout(1, items.size, 10, 10))
        items.forEach { panel.add(it) }
        return panel
    }

    private fun makePanel(
        form: JPanel, buttonPanel: JPanel, table: JTable
    ): JPanel {
        val top = JPanel(BorderLayout(10, 10))
        top.add(form, BorderLayout.CENTER)
        top.add(buttonPanel, BorderLayout.SOUTH)

        val panel = JPanel(BorderLayout(10, 10))
        panel.add(top, BorderLayout.NORTH)
        panel.add(JScrollPane(table), BorderLayout.CENTER)

        table.setSelectionMode(
            ListSelectionModel.SINGLE_SELECTION
        )

        return panel
    }

    private fun commaList(text: String): List<String> {
        return text.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    }

    // Convert HH:mm format into minutes from midnight
    private fun parseTime(text: String): Int? {
        val value = text.trim()

        if (!value.matches(Regex("\\d{2}:\\d{2}"))) {
            return null
        }

        val parts = value.split(":")
        val hours = parts[0].toIntOrNull() ?: return null
        val minutes = parts[1].toIntOrNull() ?: return null

        if (hours == 24 && minutes == 0) {
            return 1440
        }

        if (hours !in 0..23 || minutes !in 0..59) {
            return null
        }

        return hours * 60 + minutes
    }

    // Convert minutes from midnight into HH:mm format
    private fun formatTime(minutes: Int): String {
        val hours = minutes / 60
        val remainingMinutes = minutes % 60

        return "%02d:%02d".format(hours, remainingMinutes)
    }

    private fun validDate(date: String): Boolean {
        return try {
            val formatter = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT)

            LocalDate.parse(date, formatter)
            true
        } catch (e: DateTimeParseException) {
            false
        }
    }

    // RESCUE CASE MANAGEMENT

    // Create the interface for animal resource matching
    private fun createResourceMatchingPanel(): JPanel {

        val service = ResourceMatchingService()

        // Collect animal resource requirements
        val animalIdField = JTextField()
        val enclosureTypeField = JTextField()
        val minimumSpaceField = JTextField()
        val equipmentField = JTextField()
        val qualificationsField = JTextField()

        // Organise the resource requirements form
        val form = JPanel(GridLayout(5, 2, 10, 10))

        form.border = BorderFactory.createTitledBorder(
            "Animal Resource Requirements"
        )

        addField(form, "Animal ID:", animalIdField)
        addField(form, "Enclosure Type:", enclosureTypeField)
        addField(form, "Minimum Space (m²):", minimumSpaceField)
        addField(form, "Required Equipment:", equipmentField)
        addField(form, "Required Qualifications:", qualificationsField)

        // Create buttons for matching and clearing inputs
        val find = JButton("Find Matching Resources")
        val clear = JButton("Clear Fields")

        // Create a table to display suitable resource combinations
        val model = newTableModel(
            "Animal ID", "Species", "Facility ID", "Facility Name", "Staff ID", "Staff Name", "Equipment"
        )

        val table = JTable(model)

        val panel = makePanel(
            form, buttons(find, clear), table
        )
        // Read and validate the animal resource requirements
        find.addActionListener {

            model.rowCount = 0

            val animalId = animalIdField.text.trim().toIntOrNull()
            val enclosureType = enclosureTypeField.text.trim()
            val minimumSpace = minimumSpaceField.text.trim().toDoubleOrNull()

            val requiredEquipment = commaList(equipmentField.text)
            val requiredQualifications = commaList(qualificationsField.text)

            if (animalId == null || animalId <= 0 || enclosureType.isBlank() || minimumSpace == null || !minimumSpace.isFinite() || minimumSpace <= 0.0) {
                showMessage("Please enter valid resource requirements.")
                return@addActionListener
            }

            // Find the registered animal using its ID
            val animal = animalAdmissionManager.getRegisteredAnimals().find { it.id == animalId }

            if (animal == null) {
                showMessage("Animal not found. Please register the animal first.")
                return@addActionListener
            }
            // Save the validated resource matching requirements
            DataStorage.saveMatchingRequirements(
                listOf(
                    animalIdField.text,
                    enclosureTypeField.text,
                    minimumSpaceField.text,
                    equipmentField.text,
                    qualificationsField.text
                )
            )

            // Find suitable resource combinations using the Scala algorithm
            val results = service.findMatches(
                animal,
                enclosureType,
                minimumSpace,
                requiredEquipment,
                requiredQualifications,
                facilities,
                staffList,
                equipments
            )
            // Notify the user when no suitable resources are available
            if (results.isEmpty()) {
                showMessage("No suitable resource combinations found.")
                return@addActionListener
            }
            // Display each valid resource combination in the results table
            results.forEach { result ->

                val equipmentDetails = CollectionConverters.asJava(result.equipment()).joinToString(", ") {
                        "${it.id()} - ${it.equipmentType()}"
                    }

                model.addRow(
                    arrayOf<Any>(
                        animal.id,
                        animal.species,
                        result.facility().id(),
                        result.facility().name(),
                        result.staff().id(),
                        result.staff().name(),
                        equipmentDetails
                    )
                )
            }

// Inform the user about the number of matching combinations
            showMessage("${results.size} suitable resource combinations found.")
        }

        // Clear resource requirements and previous results
        clear.addActionListener {
            listOf(
                animalIdField,
                enclosureTypeField,
                minimumSpaceField,
                equipmentField,
                qualificationsField
            ).forEach { it.text = "" }

            model.rowCount = 0

            // Remove saved resource matching requirements
            DataStorage.clearMatchingRequirements()
        }
        // Restore the last saved resource matching requirements
        val savedRequirements = DataStorage.loadMatchingRequirements()

        if (savedRequirements.size == 5) {

            val savedAnimalId = savedRequirements[0].toIntOrNull()

            // Check that the saved animal still exists
            if (animalAdmissionManager.getRegisteredAnimals()
                    .any { it.id == savedAnimalId }) {

                animalIdField.text = savedRequirements[0]
                enclosureTypeField.text = savedRequirements[1]
                minimumSpaceField.text = savedRequirements[2]
                equipmentField.text = savedRequirements[3]
                qualificationsField.text = savedRequirements[4]

                // Generate matching results using current resources
                SwingUtilities.invokeLater {
                    find.doClick()
                }
            }
        }

        return panel
    }

    private fun createRescuePanel(): JPanel {
        val form = JPanel(GridLayout(10, 2, 10, 10))
        form.border = BorderFactory.createTitledBorder(
            "Rescue Case Details"
        )

        addField(form, "Case Reference:", caseReferenceField)
        addField(form, "Rescue Date:", rescueDateField)
        addField(form, "Location:", locationField)
        addField(form, "Animal Species:", speciesField)
        addField(form, "Number of Animals:", animalCountField)
        addField(form, "Reported Condition:", conditionField)
        addField(form, "Initial Assessment:", assessmentField)
        addField(form, "Required Care:", careField)
        addField(form, "Case Status:", statusField)
        addField(form, "Additional Notes:", notesField)

        val save = JButton("Save Case")
        val edit = JButton("Edit Case")
        val delete = JButton("Delete Case")
        val clear = JButton("Clear Fields")

        val panel = makePanel(
            form, buttons(save, edit, delete, clear), caseTable
        )

        caseTable.selectionModel.addListSelectionListener {
            if (!it.valueIsAdjusting && caseTable.selectedRow >= 0) {
                val row = caseTable.convertRowIndexToModel(
                    caseTable.selectedRow
                )
                displayCase(cases[row])
            }
        }

        save.addActionListener {
            val record = readCaseForm() ?: return@addActionListener

            if (cases.any {
                    it.reference.equals(
                        record.reference, ignoreCase = true
                    )
                }) {
                showMessage("Case reference already exists.")
                return@addActionListener
            }

            val rescueCase = RescueCase(
                caseReference = record.reference,
                rescueDate = record.date,
                location = record.location,
                reportedCondition = record.condition,
                status = record.status,
                reportedAnimalCount = record.animalCount,
                initialAssessment = record.assessment,
                requiredCare = record.care,
                additionalNotes = record.notes
            )

            animalAdmissionManager.registerRescueCase(rescueCase)

            val createdAnimalIds = mutableListOf<Int>()

            repeat(record.animalCount) {
                val animal = Animal(
                    id = nextAnimalId++,
                    species = record.species,
                    condition = record.condition,
                    careRequirements = record.care,
                    rehabilitationStatus = record.status
                )

                animalAdmissionManager.registerAnimal(animal)

                animalAdmissionManager.linkAnimalToRescueCase(
                    animal.id, rescueCase.caseReference
                )

                createdAnimalIds.add(animal.id)
            }

            rescueCases.add(rescueCase)
            cases.add(record)

            if (!persistTaskCOrWarn()) return@addActionListener
            refreshCaseTable()
            clearCaseFields()

            showMessage(
                "Rescue case added successfully!\n" + "Registered Animal IDs: " + createdAnimalIds.joinToString(", ")
            )
        }

        edit.addActionListener {
            val selected = caseTable.selectedRow

            if (selected < 0) {
                showMessage("Please select a case to edit.")
                return@addActionListener
            }

            val row = caseTable.convertRowIndexToModel(selected)
            val record = readCaseForm() ?: return@addActionListener
            val previous = cases[row]
            val existingCase = rescueCases[row]

            if (record.reference != previous.reference) {
                showMessage(
                    "Case Reference cannot be changed after registration."
                )
                return@addActionListener
            }

            if (cases.withIndex().any {
                    it.index != row && it.value.reference.equals(
                        record.reference, ignoreCase = true
                    )
                }) {
                showMessage("Case reference already exists.")
                return@addActionListener
            }

            if (record.animalCount != existingCase.animals.size) {
                showMessage(
                    "Animal count cannot be changed during editing. " + "Existing animal registrations and allocations " + "must remain consistent."
                )
                return@addActionListener
            }

            existingCase.reportedCondition = record.condition
            existingCase.status = record.status
            existingCase.initialAssessment = record.assessment
            existingCase.requiredCare = record.care
            existingCase.additionalNotes = record.notes


            existingCase.animals.forEach { animal ->
                animal.species = record.species
                animal.condition = record.condition
                animal.careRequirements = record.care
            }


            cases[row] = record

            if (!persistTaskCOrWarn()) return@addActionListener
            refreshCaseTable()
            clearCaseFields()
            showMessage("Rescue case updated successfully!")
        }

        delete.addActionListener {
            val selected = caseTable.selectedRow

            if (selected < 0) {
                showMessage("Please select a case to delete.")
                return@addActionListener
            }

            val row = caseTable.convertRowIndexToModel(selected)
            val rescueCase = rescueCases[row]

            val allocatedIds = animalAdmissionManager.getAllocations().filter { it.active }.map { it.animal.id }.toSet()

            if (rescueCase.animals.any { it.id in allocatedIds }) {
                showMessage(
                    "Cannot delete a case containing animals " + "with active allocations. Cancel them first."
                )
                return@addActionListener
            }

            // Check for linked care activities
            val animalIds = rescueCase.animals.map { it.id }.toSet()

            val linkedActivities = DataStorage.loadCareActivities()
                .any { it.animalId() in animalIds }

            if (linkedActivities) {
                showMessage(
                    "Please remove the linked care activities before deleting this case."
                )
                return@addActionListener
            }

// Check for saved resource matching requirements
            val savedRequirements = DataStorage.loadMatchingRequirements()
            val matchingAnimalId = savedRequirements.firstOrNull()?.toIntOrNull()

            if (matchingAnimalId in animalIds) {
                showMessage(
                    "Please clear the saved resource matching requirements before deleting this case."
                )
                return@addActionListener
            }

// Validate deletion before removing any records
            try {
                animalAdmissionManager.validateRescueCaseDeletion(
                    rescueCase.caseReference
                )
            } catch (e: IllegalArgumentException) {
                showMessage(e.message ?: "This rescue case cannot be deleted.")
                return@addActionListener
            }

            // Ask for confirmation before deleting the case
            if (!confirmDeletion(
                    "Are you sure you want to delete this rescue case " +
                            "and its registered animals?"
                )
            ) {
                return@addActionListener
            }

// Remove the case and its associated animal records
            animalAdmissionManager.deleteRescueCase(
                rescueCase.caseReference
            )

            rescueCases.removeAt(row)
            cases.removeAt(row)

// Save the updated records
            val saved = persistTaskCOrWarn()

// Refresh the rescue case table
            refreshCaseTable()
            clearCaseFields()

            if (saved) {
                showMessage("Rescue case deleted successfully!")
            }
        }

        clear.addActionListener {
            clearCaseFields()
        }

        return panel
    }

    private fun readCaseForm(): CaseRecord? {
        val reference = caseReferenceField.text.trim()
        val date = rescueDateField.text.trim()
        val location = locationField.text.trim()
        val species = speciesField.text.trim()
        val count = animalCountField.text.trim().toIntOrNull()
        val condition = conditionField.text.trim()
        val assessment = assessmentField.text.trim()
        val care = careField.text.trim()
        val status = statusField.text.trim()
        val notes = notesField.text.trim()

        if (reference.isBlank() || location.isBlank() || species.isBlank() || count == null || count <= 0 || condition.isBlank() || assessment.isBlank() || care.isBlank() || status.isBlank()) {
            showMessage(
                "Please enter valid required information. " + "Number of animals must be greater than zero."
            )
            return null
        }

        if (!validDate(date)) {
            showMessage(
                "Please enter a valid date in YYYY-MM-DD format."
            )
            return null
        }

        return CaseRecord(
            reference, date, location, species, count, condition, assessment, care, status, notes
        )
    }

    private fun displayCase(record: CaseRecord) {
        caseReferenceField.text = record.reference
        rescueDateField.text = record.date
        locationField.text = record.location
        speciesField.text = record.species
        animalCountField.text = record.animalCount.toString()
        conditionField.text = record.condition
        assessmentField.text = record.assessment
        careField.text = record.care
        statusField.text = record.status
        notesField.text = record.notes
    }

    private fun refreshCaseTable() {
        caseTableModel.rowCount = 0

        cases.forEachIndexed { index, record ->
            caseTableModel.addRow(
                arrayOf<Any>(
                    record.reference,
                    record.date,
                    record.location,
                    record.species,
                    rescueCases[index].getAnimalCount(),
                    record.condition,
                    record.status,
                    rescueCases[index].animals.joinToString(", ") {
                        it.id.toString()
                    }
                )
            )
        }
    }

    private fun clearCaseFields() {
        listOf(
            caseReferenceField,
            rescueDateField,
            locationField,
            speciesField,
            animalCountField,
            conditionField,
            assessmentField,
            careField,
            statusField,
            notesField
        ).forEach { it.text = "" }

        caseTable.clearSelection()
    }

    // FACILITY MANAGEMENT

    private fun createFacilityPanel(): JPanel {
        val idField = JTextField()
        val nameField = JTextField()
        val locationField = JTextField()
        val capacityField = JTextField()
        val speciesField = JTextField()
        val featuresField = JTextField()
        // Collect enclosure requirements for resource matching
        val enclosureTypeField = JTextField()
        val spaceField = JTextField()
        val availableBox = JCheckBox("Available", true)

        val form = JPanel(GridLayout(9, 2, 10, 10))
        form.border = BorderFactory.createTitledBorder(
            "Facility Details"
        )
        addField(form, "Facility ID:", idField)
        addField(form, "Facility Name:", nameField)
        addField(form, "Location:", locationField)
        addField(form, "Capacity:", capacityField)
        addField(form, "Suitable Species:", speciesField)
        addField(form, "Available Facilities:", featuresField)
        // Allow users to enter enclosure type and physical space
        addField(form, "Enclosure Type:", enclosureTypeField)
        addField(form, "Physical Space (m²):", spaceField)

        form.add(JLabel("Facility Availability:"))
        form.add(availableBox)

        val save = JButton("Save Facility")
        val edit = JButton("Edit Facility")
        val delete = JButton("Delete Facility")
        val clear = JButton("Clear Fields")

        val panel = makePanel(
            form, buttons(save, edit, delete, clear), facilityTable
        )
        val showUnavailable = JCheckBox("Show unavailable facilities", false)

        val sorter = javax.swing.table.TableRowSorter(facilityTableModel)
        facilityTable.rowSorter = sorter

        fun updateFacilityFilter() {
            sorter.rowFilter = if (showUnavailable.isSelected) {
                null
            } else {
                RowFilter.regexFilter<DefaultTableModel, Int>("^true$", 6)
            }
        }

        showUnavailable.addActionListener {
            updateFacilityFilter()
        }

        panel.add(showUnavailable, BorderLayout.SOUTH)
        updateFacilityFilter()
        fun clearFields() {
            // Clear all facility input fields
            listOf(
                idField,
                nameField,
                locationField,
                capacityField,
                speciesField,
                featuresField,
                enclosureTypeField,
                spaceField
            ).forEach { it.text = "" }
            availableBox.isSelected = true
            facilityTable.clearSelection()
        }

        fun refresh() {
            facilityTableModel.rowCount = 0

            facilities.forEach { facility ->
                facilityTableModel.addRow(
                    arrayOf<Any>(
                        facility.facilityId,
                        facility.name,
                        facility.location,
                        facility.capacity,
                        facility.suitableSpecies.joinToString(", "),
                        facility.availableFacilities.joinToString(", "),
                        facility.available,
                        // Display enclosure details in the facility table
                        facility.enclosureType,
                        facility.space
                    )
                )
            }
        }
        refresh()
        fun readFacility(): Facility? {
            val id = idField.text.trim().toIntOrNull()
            val name = nameField.text.trim()
            val location = locationField.text.trim()
            val capacity = capacityField.text.trim().toIntOrNull()
            val species = commaList(speciesField.text)
            // Read enclosure details entered by the user
            val enclosureType = enclosureTypeField.text.trim()
            val space = spaceField.text.trim().toDoubleOrNull()
            val features = commaList(featuresField.text)

            if (id == null || id <= 0 || name.isBlank() || location.isBlank() || capacity == null || capacity <= 0 || species.isEmpty() || enclosureType.isBlank() || space == null || !space.isFinite() || space <= 0.0) {
                showMessage("Please enter valid facility details.")
                return null
            }

            return Facility(
                facilityId = id,
                name = name,
                location = location,
                capacity = capacity,
                suitableSpecies = species,
                available = availableBox.isSelected,
                availableFacilities = features,
                enclosureType = enclosureType,
                space = space
            )
        }

        facilityTable.selectionModel.addListSelectionListener {
            if (!it.valueIsAdjusting && facilityTable.selectedRow >= 0) {
                val row = facilityTable.convertRowIndexToModel(
                    facilityTable.selectedRow
                )
                val facility = facilities[row]

                idField.text = facility.facilityId.toString()
                nameField.text = facility.name
                locationField.text = facility.location
                capacityField.text = facility.capacity.toString()
                speciesField.text = facility.suitableSpecies.joinToString(", ")
                featuresField.text = facility.availableFacilities.joinToString(", ")
                availableBox.isSelected = facility.available
                //Display saved enlcosure details when a facility is selected
                enclosureTypeField.text = facility.enclosureType
                spaceField.text = facility.space.toString()
            }
        }

        save.addActionListener {
            val facility = readFacility() ?: return@addActionListener

            if (facilities.any {
                    it.facilityId == facility.facilityId
                }) {
                showMessage("Facility ID already exists.")
                return@addActionListener
            }

            facilities.add(facility)
            DataStorage.saveFacilities(facilities)
            refresh()
            clearFields()


            showMessage("Facility added successfully!")
        }

        edit.addActionListener {
            val selected = facilityTable.selectedRow

            if (selected < 0) {
                showMessage("Please select a facility to edit.")
                return@addActionListener
            }

            val row = facilityTable.convertRowIndexToModel(selected)
            val previous = facilities[row]

            if (previous.currentAnimals > 0) {
                showMessage(
                    "Cannot edit a facility with active allocations. " + "Cancel the allocations first."
                )
                return@addActionListener
            }

            val updated = readFacility() ?: return@addActionListener

            if (facilities.withIndex().any {
                    it.index != row && it.value.facilityId == updated.facilityId
                }) {
                showMessage("Facility ID already exists.")
                return@addActionListener
            }

            val referenced = animalAdmissionManager.getAllocations().any { it.facility === previous }

            if (referenced) {
                showMessage(
                    "This facility has allocation history. " + "Editing is restricted to preserve references."
                )
                return@addActionListener
            }

            facilities[row] = updated
            DataStorage.saveFacilities(facilities)
            refresh()
            clearFields()

            showMessage("Facility updated successfully!")
        }

        delete.addActionListener {
            val selected = facilityTable.selectedRow

            if (selected < 0) {
                showMessage("Please select a facility to delete.")
                return@addActionListener
            }

            val row = facilityTable.convertRowIndexToModel(selected)
            val facility = facilities[row]

            val relatedAllocations = animalAdmissionManager
                .getAllocations()
                .filter { it.facility.facilityId == facility.facilityId }

            if (facility.currentAnimals > 0 ||
                relatedAllocations.any { it.active }) {

                showMessage(
                    "Cannot delete a facility with active allocations. " +
                            "Cancel the allocations first."
                )
                return@addActionListener
            }

            if (relatedAllocations.isNotEmpty()) {
                if (confirmDeletion(
                        "This facility has allocation history. " +
                                "Would you like to deactivate it instead?"
                    )
                ) {
                    facility.available = false
                    DataStorage.saveFacilities(facilities)
                    refresh()
                    clearFields()
                    showMessage("Facility deactivated successfully!")
                }
                return@addActionListener
            }
            if (confirmDeletion(
                    "Are you sure you want to delete this facility?"
                )
            ) {
                facilities.removeAt(row)
                DataStorage.saveFacilities(facilities)
                refresh()
                clearFields()
                showMessage("Facility deleted successfully!")
            }
        }

        clear.addActionListener {
            clearFields()
        }

        return panel
    }


    // EQUIPMENT MANAGEMENT


    private fun createEquipmentPanel(): JPanel {
        val idField = JTextField()
        val typeField = JTextField()
        val quantityField = JTextField()
        val locationField = JTextField()
        val availableBox = JCheckBox("Available", true)

        val form = JPanel(GridLayout(5, 2, 10, 10))
        form.border = BorderFactory.createTitledBorder(
            "Equipment Details"
        )

        addField(form, "Equipment ID:", idField)
        addField(form, "Equipment Type:", typeField)
        addField(form, "Quantity:", quantityField)
        addField(form, "Location:", locationField)

        form.add(JLabel("Equipment Availability:"))
        form.add(availableBox)

        val save = JButton("Save Equipment")
        val edit = JButton("Edit Equipment")
        val delete = JButton("Delete Equipment")
        val clear = JButton("Clear Fields")

        val panel = makePanel(
            form, buttons(save, edit, delete, clear), equipmentTable
        )

        fun clearFields() {
            listOf(
                idField, typeField, quantityField, locationField
            ).forEach { it.text = "" }

            availableBox.isSelected = true
            equipmentTable.clearSelection()
        }

        fun refresh() {
            equipmentTableModel.rowCount = 0

            equipments.forEach { equipment ->
                equipmentTableModel.addRow(
                    arrayOf<Any>(
                        equipment.equipmentId,
                        equipment.equipmentType,
                        equipment.quantity,
                        equipment.location,
                        equipment.available
                    )
                )
            }
        }

        refresh() // Show equipment loaded from the persistence file on startup.

        fun readEquipment(): Equipment? {
            val id = idField.text.trim().toIntOrNull()
            val type = typeField.text.trim()
            val quantity = quantityField.text.trim().toIntOrNull()
            val location = locationField.text.trim()

            if (id == null || id <= 0 || type.isBlank() || quantity == null || quantity < 0 || location.isBlank()) {
                showMessage("Please enter valid equipment details.")
                return null
            }

            return Equipment(
                equipmentId = id,
                equipmentType = type,
                quantity = quantity,
                location = location,
                available = availableBox.isSelected
            )
        }

        equipmentTable.selectionModel.addListSelectionListener {
            if (!it.valueIsAdjusting && equipmentTable.selectedRow >= 0) {
                val row = equipmentTable.convertRowIndexToModel(
                    equipmentTable.selectedRow
                )

                val equipment = equipments[row]

                idField.text = equipment.equipmentId.toString()
                typeField.text = equipment.equipmentType
                quantityField.text = equipment.quantity.toString()
                locationField.text = equipment.location
                availableBox.isSelected = equipment.available
            }
        }

        save.addActionListener {
            val equipment = readEquipment() ?: return@addActionListener

            if (equipments.any {
                    it.equipmentId == equipment.equipmentId
                }) {
                showMessage("Equipment ID already exists.")
                return@addActionListener
            }

            equipments.add(equipment)
            DataStorage.saveEquipment(equipments)
            refresh()
            clearFields()

            showMessage("Equipment added successfully!")
        }

        edit.addActionListener {
            val selected = equipmentTable.selectedRow

            if (selected < 0) {
                showMessage("Please select equipment to edit.")
                return@addActionListener
            }

            val row = equipmentTable.convertRowIndexToModel(selected)
            val updated = readEquipment() ?: return@addActionListener

            if (equipments.withIndex().any {
                    it.index != row && it.value.equipmentId == updated.equipmentId
                }) {
                showMessage("Equipment ID already exists.")
                return@addActionListener
            }

            equipments[row] = updated
            DataStorage.saveEquipment(equipments)
            refresh()
            clearFields()

            showMessage("Equipment updated successfully!")
        }

        delete.addActionListener {
            val selected = equipmentTable.selectedRow

            if (selected < 0) {
                showMessage("Please select equipment to delete.")
                return@addActionListener
            }

            val row = equipmentTable.convertRowIndexToModel(selected)

            if (confirmDeletion(
                    "Are you sure you want to delete this equipment?"
                )
            ) {
                equipments.removeAt(row)
                DataStorage.saveEquipment(equipments)
                refresh()
                clearFields()
                showMessage("Equipment deleted successfully!")
            }
        }

        clear.addActionListener {
            clearFields()
        }

        return panel
    }

    // STAFF MANAGEMENT

    private fun createStaffPanel(): JPanel {
        val idField = JTextField()
        val nameField = JTextField()
        val roleField = JTextField()
        val qualificationsField = JTextField()

        // collect staff working hours for care plan scheduling
        val startTimeField = JTextField("09:00")
        val endTimeField = JTextField("17:00")

        val availableBox = JCheckBox("Available", true)

        val form = JPanel(GridLayout(7, 2, 10, 10))
        form.border = BorderFactory.createTitledBorder(
            "Staff Details"
        )

        addField(form, "Staff ID:", idField)
        addField(form, "Staff Name:", nameField)
        addField(form, "Role:", roleField)
        addField(form, "Qualifications:", qualificationsField)
        addField(form, "Working Start Time (HH:MM):", startTimeField)
        addField(form, "Working End Time (HH:MM):", endTimeField)

        form.add(JLabel("Availability:"))
        form.add(availableBox)

        val save = JButton("Save Staff")
        val edit = JButton("Edit Staff")
        val delete = JButton("Delete Staff")
        val clear = JButton("Clear Fields")

        val panel = makePanel(
            form, buttons(save, edit, delete, clear), staffTable
        )

        fun clearFields() {
            listOf(
                idField, nameField, roleField, qualificationsField
            ).forEach { it.text = "" }

            // Reset working hours to their default values
            startTimeField.text = "09:00"
            endTimeField.text = "17:00"

            availableBox.isSelected = true
            staffTable.clearSelection()
        }

        fun refresh() {
            staffTableModel.rowCount = 0

            staffList.forEach { staff ->
                staffTableModel.addRow(
                    arrayOf<Any>(
                        staff.staffId,
                        staff.name,
                        staff.role,
                        staff.qualifications.joinToString(", "),
                        staff.available,
                        formatTime(staff.startTime),
                        formatTime(staff.endTime)
                    )
                )
            }
        }

        refresh() // Show staff loaded from the persistence file on startup.

        fun readStaff(): Staff? {
            val id = idField.text.trim().toIntOrNull()
            val name = nameField.text.trim()
            val role = roleField.text.trim()
            val qualifications = commaList(qualificationsField.text)

            // Convert working hours into minutes for scheduling
            val startTime = parseTime(startTimeField.text)
            val endTime = parseTime(endTimeField.text)

            // Validate staff details
            if (id == null || id <= 0 || name.isBlank() || role.isBlank() || qualifications.isEmpty()) {
                showMessage("Please enter valid staff details.")
                return null
            }

            // Validate working hours
            if (startTime == null || endTime == null || startTime >= endTime) {
                showMessage(
                    "Please enter valid working hours in HH:mm format. " + "Start time must be before end time."
                )
                return null
            }

            return Staff(
                staffId = id,
                name = name,
                role = role,
                qualifications = qualifications,
                available = availableBox.isSelected,
                startTime = startTime,
                endTime = endTime
            )
        }

        staffTable.selectionModel.addListSelectionListener {
            if (!it.valueIsAdjusting && staffTable.selectedRow >= 0) {
                val row = staffTable.convertRowIndexToModel(
                    staffTable.selectedRow
                )

                val staff = staffList[row]

                idField.text = staff.staffId.toString()
                nameField.text = staff.name
                roleField.text = staff.role
                qualificationsField.text = staff.qualifications.joinToString(", ")
                availableBox.isSelected = staff.available
                // Display the selected staff member's working hours
                startTimeField.text = formatTime(staff.startTime)
                endTimeField.text = formatTime(staff.endTime)
            }
        }

        save.addActionListener {
            val staff = readStaff() ?: return@addActionListener

            if (staffList.any {
                    it.staffId == staff.staffId
                }) {
                showMessage("Staff ID already exists.")
                return@addActionListener
            }

            staffList.add(staff)
            DataStorage.saveStaff(staffList)
            refresh()
            clearFields()

            showMessage("Staff saved successfully!")
        }

        edit.addActionListener {
            val selected = staffTable.selectedRow

            if (selected < 0) {
                showMessage("Please select a staff member to edit.")
                return@addActionListener
            }

            val row = staffTable.convertRowIndexToModel(selected)
            val updated = readStaff() ?: return@addActionListener

            if (staffList.withIndex().any {
                    it.index != row && it.value.staffId == updated.staffId
                }) {
                showMessage("Staff ID already exists.")
                return@addActionListener
            }

            staffList[row] = updated
            DataStorage.saveStaff(staffList)
            refresh()
            clearFields()

            showMessage("Staff updated successfully!")
        }

        delete.addActionListener {
            val selected = staffTable.selectedRow

            if (selected < 0) {
                showMessage("Please select a staff member to delete.")
                return@addActionListener
            }

            val row = staffTable.convertRowIndexToModel(selected)

            if (confirmDeletion(
                    "Are you sure you want to delete this staff member?"
                )
            ) {
                staffList.removeAt(row)
                DataStorage.saveStaff(staffList)
                refresh()
                clearFields()
                showMessage("Staff deleted successfully!")
            }
        }

        clear.addActionListener {
            clearFields()
        }
        return panel
    }


    // CARE PLANS GUI


    private fun createCarePlansPanel(): JPanel {

        val panel = JPanel(BorderLayout(10, 10))
        val service = CarePlanService()
        // Load previously saved care activities
        val activities = DataStorage.loadCareActivities()

        // Activity input fields
        val activityIdField = JTextField()
        val animalIdField = JTextField()
        val activityNameField = JTextField()
        val durationField = JTextField("30")
        val earliestStartField = JTextField("09:00")
        val latestFinishField = JTextField("17:00")
        val skillField = JTextField()
        val facilityField = JTextField()
        val equipmentField = JTextField()
        val dependenciesField = JTextField()
        val minimumGapField = JTextField("0")

        // Create the activity input form
        val form = JPanel(GridLayout(11, 2, 5, 5))

        form.border = BorderFactory.createTitledBorder(
            "Care Activity Details"
        )

        addField(form, "Activity ID:", activityIdField)
        addField(form, "Animal ID:", animalIdField)
        addField(form, "Activity Name:", activityNameField)
        addField(form, "Duration (minutes):", durationField)
        addField(form, "Earliest Start (HH:mm):", earliestStartField)
        addField(form, "Latest Finish (HH:mm):", latestFinishField)
        addField(form, "Required Skill:", skillField)
        addField(form, "Required Facility Feature:", facilityField)
        addField(form, "Required Equipment:", equipmentField)
        addField(form, "Dependency IDs:", dependenciesField)
        addField(form, "Minimum Gap (minutes):", minimumGapField)

        // Create the activity table
        val activityModel = newTableModel(
            "Activity ID", "Animal ID", "Activity", "Duration", "Earliest Start", "Latest Finish"
        )

        // Display previously saved care activities
        activities.forEach { activity ->
            activityModel.addRow(
                arrayOf<Any>(
                    activity.id(),
                    activity.animalId(),
                    activity.name(),
                    activity.duration(),
                    formatTime(activity.earliestStart()),
                    formatTime(activity.latestFinish())
                )
            )
        }

        val activityTable = JTable(activityModel)

        activityTable.setSelectionMode(
            ListSelectionModel.SINGLE_SELECTION
        )

        // Create the generated schedule table
        val scheduleModel = newTableModel(
            "Activity ID", "Animal ID", "Activity", "Start", "End", "Staff", "Facility", "Equipment", "Status", "Reason"
        )

        val scheduleTable = JTable(scheduleModel)

        // Create action buttons
        val addButton = JButton("Add Activity")
        val removeButton = JButton("Remove Activity")
        val clearButton = JButton("Clear Fields")
        val generateButton = JButton("Generate Care Plan")

        val buttonPanel = buttons(
            addButton, removeButton, clearButton, generateButton
        )

        // Arrange the form and buttons
        val top = JPanel(BorderLayout(5, 5))

        top.add(form, BorderLayout.CENTER)
        top.add(buttonPanel, BorderLayout.SOUTH)

        // Display the list of care activities
        val activityPanel = JPanel(BorderLayout())

        activityPanel.border = BorderFactory.createTitledBorder("Care Activities")

        activityPanel.add(
            JScrollPane(activityTable), BorderLayout.CENTER
        )

        // Display the generated care plan
        val schedulePanel = JPanel(BorderLayout())

        schedulePanel.border = BorderFactory.createTitledBorder("Generated Care Plan")

        schedulePanel.add(
            JScrollPane(scheduleTable), BorderLayout.CENTER
        )

        val tables = JSplitPane(
            JSplitPane.VERTICAL_SPLIT, activityPanel, schedulePanel
        )

        tables.resizeWeight = 0.4

        panel.add(top, BorderLayout.NORTH)
        panel.add(tables, BorderLayout.CENTER)

        // Reset all input fields
        fun clearFields() {
            activityIdField.text = ""
            animalIdField.text = ""
            activityNameField.text = ""
            durationField.text = "30"
            earliestStartField.text = "09:00"
            latestFinishField.text = "17:00"
            skillField.text = ""
            facilityField.text = ""
            equipmentField.text = ""
            dependenciesField.text = ""
            minimumGapField.text = "0"

            activityTable.clearSelection()
        }

        // Clear the activity input form
        clearButton.addActionListener {
            clearFields()
        }

        // Remove the selected activity
        removeButton.addActionListener {

            val selectedRow = activityTable.selectedRow

            if (selectedRow == -1) {
                showMessage("Please select an activity to remove.")
            } else {

                val modelRow = activityTable.convertRowIndexToModel(selectedRow)

                activities.removeAt(modelRow)
                activityModel.removeRow(modelRow)
                DataStorage.saveCareActivities(activities)

                // Clear outdated scheduling results
                scheduleModel.rowCount = 0
            }
        }

        // Validate activity details
        addButton.addActionListener {

            val activityId = activityIdField.text.trim().toIntOrNull()

            val animalId = animalIdField.text.trim().toIntOrNull()

            val activityName = activityNameField.text.trim()

            val duration = durationField.text.trim().toIntOrNull()

            val earliestStart = parseTime(earliestStartField.text)

            val latestFinish = parseTime(latestFinishField.text)

            val skill = skillField.text.trim()
            val facility = facilityField.text.trim()

            val minimumGap = minimumGapField.text.trim().toIntOrNull()

            if (activityId == null || activityId <= 0 || animalId == null || animalId <= 0 || activityName.isBlank() || duration == null || duration <= 0 || earliestStart == null || latestFinish == null || minimumGap == null || minimumGap < 0 || skill.isBlank() || facility.isBlank()) {
                showMessage("Please enter valid activity details.")
                return@addActionListener
            }

            // Prevent duplicate activity IDs
            if (activities.any { it.id() == activityId }) {
                showMessage("Activity ID already exists.")
                return@addActionListener
            }

            // Check whether the animal is registered
            if (animalAdmissionManager.getRegisteredAnimals().none { it.id == animalId }) {
                showMessage("Animal ID does not exist.")
                return@addActionListener
            }

            // Validate the permitted activity time window
            if (earliestStart >= latestFinish || duration > latestFinish - earliestStart) {
                showMessage("Invalid activity time window.")
                return@addActionListener
            }

            // Read the required equipment types
            val requiredEquipment = commaList(equipmentField.text).map { it.lowercase(java.util.Locale.ROOT) }.toSet()

// Read and validate activity dependencies
            val dependencyValues = commaList(dependenciesField.text).map { it.toIntOrNull() }

            if (dependencyValues.any {
                    it == null || it <= 0 || it == activityId
                }) {
                showMessage("Please enter valid dependency IDs.")
                return@addActionListener
            }

            val dependencies = dependencyValues.filterNotNull().toSet()

            if (minimumGap > 1440) {
                showMessage("Minimum gap cannot exceed 1440 minutes.")
                return@addActionListener
            }

// Create a Scala care activity using the validated inputs
            val activity = CareActivity(
                activityId,
                animalId,
                activityName,
                duration,
                earliestStart,
                latestFinish,
                skill,
                facility,
                CollectionConverters.asScala(requiredEquipment).toSet(),
                CollectionConverters.asScala(dependencies).toSet(),
                minimumGap
            )

// Store the activity and display it in the table
            activities.add(activity)
            DataStorage.saveCareActivities(activities)

            activityModel.addRow(
                arrayOf<Any>(
                    activityId, animalId, activityName, duration, formatTime(earliestStart), formatTime(latestFinish)
                )
            )

// Clear outdated results and reset the form
            scheduleModel.rowCount = 0
            clearFields()

            showMessage("Care activity added successfully.")
        }
        // Generate a care plan using the current application data
        generateButton.addActionListener {

            if (activities.isEmpty()) {
                showMessage("Please add at least one care activity.")
                return@addActionListener
            }

            val result = service.generateCarePlan(
                animalAdmissionManager.getRegisteredAnimals(),
                activities,
                staffList,
                facilities,
                equipments
            )

            scheduleModel.rowCount = 0

            val scheduled = CollectionConverters.asJava(
                result.scheduled()
            ).sortedBy { it.startTime() }

            val unscheduled = CollectionConverters.asJava(
                result.unscheduled()
            )

            // Display successfully scheduled activities
            scheduled.forEach { entry ->

                val equipmentDetails = CollectionConverters
                    .asJava(entry.equipment())
                    .joinToString(", ") { it.equipmentType() }

                scheduleModel.addRow(
                    arrayOf<Any>(
                        entry.activity().id(),
                        entry.activity().animalId(),
                        entry.activity().name(),
                        formatTime(entry.startTime()),
                        formatTime(entry.endTime()),
                        entry.staff().name(),
                        entry.facility().name(),
                        equipmentDetails,
                        "Scheduled",
                        ""
                    )
                )
            }

            // Display activities that could not be scheduled
            unscheduled.forEach { entry ->
                scheduleModel.addRow(
                    arrayOf<Any>(
                        entry.activity().id(),
                        entry.activity().animalId(),
                        entry.activity().name(),
                        "-",
                        "-",
                        "-",
                        "-",
                        "-",
                        "Unscheduled",
                        entry.reason()
                    )
                )
            }

            showMessage(
                "Care plan generated.\n" +
                        "Scheduled activities: ${scheduled.size}\n" +
                        "Unscheduled activities: ${unscheduled.size}"
            )
        }
        // Automatically generate a care plan from saved activities
        if (activities.isNotEmpty()) {
            SwingUtilities.invokeLater {
                generateButton.doClick()
            }
        }
        return panel
    }
}

fun main() {
    SwingUtilities.invokeLater {
        RescueManagementGUI().isVisible = true
    }
}