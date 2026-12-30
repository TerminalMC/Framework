package util

import org.gradle.api.Project
import org.gradle.api.artifacts.ExternalModuleDependency

import java.util.function.BiFunction

class PropUtil {
    
    final Project project
    
    PropUtil(Project project) {
        this.project = project
    }
    
    /**
     * @return {@code true} if the property is set.
     */
    boolean has(String propertyName) {
        return project.hasProperty(propertyName) && !get(propertyName).isBlank()
    }
    
    /**
     * @return the value of the property.
     */
    String get(String propertyName) {
        final Object value = project.property(propertyName)
        return value != null ? value.toString() : ""
    }
    
    /**
     * @return the value of the property if it exists, an empty string otherwise.
     */
    String safe(String propertyName) {
        return has(propertyName) ? get(propertyName) : ""
    }
    
    /**
     * @return the value of the property, split on newline (if present) or comma (otherwise).
     */
    String[] list(String propertyName) {
        return split(get(propertyName))
    }
    
    /**
     * @return the value of the property split on newline (if present) or comma (otherwise) if it is
     * set, an empty list otherwise.
     */
    String[] safeList(String propertyName) {
        return has(propertyName) ? list(propertyName) : []
    }
    
    /**
     * Applies configured dependencies for a subproject.
     *
     * @param subprojectName the subproject name.
     * @param selector the dependency configuration selector.
     */
    void applyDependencies(
        String subprojectName,
        BiFunction<String, Object, Closure<ExternalModuleDependency>> selector
    ) {
        safeList("${subprojectName}_deps").each { String dep ->
            try {
                final String[] depData = list("d_${subprojectName}_${dep}")
                if (depData[0] != "-") {
                    final String[] mavenData = depData[0].split(":")
                    final String mavenGroup = mavenData[3]
                    final String mavenProject = mavenData[4]
                    final String subVersion = ((mavenData.length > 6 && mavenData[6] != "-")
                        ? project.property(mavenData[6])
                        : project.property("v_${dep}")).toString()
                    final String mavenVersion = "${mavenData[5]}".replace("\$v", subVersion)
                    String gradleDep = "${mavenGroup}:${mavenProject}:${mavenVersion}"
                    for (int i = 2; i >= 0; i--) {
                        gradleDep = selector.apply(mavenData[i], gradleDep)
                    }
                }
            } catch (Exception e) {
                logger.error("Error processing Gradle dependency '${dep}' for subproject '${subprojectName}'. Check dependency property format.")
                throw e
            }
        }
    }
    
    /**
     * Splits a comma or newline separated list into its component strings.
     *
     * If a newline character is present, split will be done on said character. Otherwise, split
     * will be done on the comma character. Each component string will be automatically stripped,
     * and blank component strings will be removed.
     *
     * When specifying a newline-separated list in `gradle.properties` the newline character must be
     * included literally, as the use of `\` to continue the property value on the next line cannot
     * be detected. Use `\n` in-line or `\n\` at the end of each line to split correctly.*/
    static String[] split(String... input) {
        final List<String> all = []
        for (String str : input) {
            all.addAll(
                str.split(str.contains("\n") ? "\n" : ",")
                   .findAll { !it.isBlank() }
                   .collect { it.strip() }
            )
        }
        return all
    }
}
