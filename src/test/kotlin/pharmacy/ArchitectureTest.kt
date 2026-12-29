package pharmacy

import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses
import com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices
import org.junit.jupiter.api.Test

class ArchitectureTest {

    private val classes = ClassFileImporter()
        .withImportOption(ImportOption.DoNotIncludeTests())
        .importPackages("pharmacy")

    @Test
    fun `packages do not depend on each other in circles`() {
        slices().matching("pharmacy.(*)..").should().beFreeOfCycles().check(classes)
        listOf("inventory", "messaging", "prescription").forEach {
            slices().matching("pharmacy.$it.(*)..").should().beFreeOfCycles().check(classes)
        }
    }

    @Test
    fun `inventory and messaging know nothing about prescriptions`() {
        noClasses().that().resideInAnyPackage("..inventory..", "..messaging..")
            .should().dependOnClassesThat().resideInAPackage("..prescription..")
            .check(classes)
    }

    @Test
    fun `a domain uses another one only through its service`() {
        noClasses().that().resideInAPackage("..prescription..")
            .should().dependOnClassesThat().resideInAnyPackage("..inventory.repository..", "..messaging.repository..")
            .check(classes)
    }

    @Test
    fun `only the controller package knows the API`() {
        noClasses().that().resideOutsideOfPackage("..controller..")
            .should().dependOnClassesThat().resideInAPackage("..controller..")
            .check(classes)
    }

    @Test
    fun `controllers and listeners reach the database only through a service`() {
        noClasses().that().resideInAnyPackage("..controller..", "..listener..")
            .should().dependOnClassesThat().resideInAPackage("..repository..")
            .check(classes)
    }
}
