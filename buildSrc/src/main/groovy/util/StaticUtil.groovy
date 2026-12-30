package util

import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.regex.Matcher
import java.util.regex.Pattern

class StaticUtil {
    /**
     * Converts a lowercase mod loader name into its formal version.
     */
    static String capsLoader(String loader) {
        return switch (loader) {
            case "fabric" -> "Fabric"
            case "quilt" -> "Quilt"
            case "forge" -> "Forge"
            case "neoforge" -> "NeoForge"
            default -> loader
        }
    }
    
    static String getUtcDateNow() {
        return LocalDate.now(ZoneId.of("UTC")).format(DateTimeFormatter.ISO_LOCAL_DATE)
    }
    
    static String getUtcYearNow() {
        return LocalDate.now(ZoneId.of("UTC")).getYear().toString()
    }
    
    /**
     * Throws {@link IllegalArgumentException} if the specified date does not represent the current
     * date in ISO-8601 form (YYYY-mm-dd).
     */
    static void validateChangelogDate(String date) throws IllegalArgumentException {
        final String currentDate = getUtcDateNow()
        if (date != currentDate) {
            throw new IllegalArgumentException(
                String.format(
                    "Changelog date '%s' does not match current date '%s'",
                    date,
                    currentDate
                )
            )
        }
    }
    
    /**
     * @returns the latest changelog from the file, verified to match the version.
     */
    static VersionChangelist getVersionChangelist(File file) {
        final Iterator<String> lines = file.readLines().iterator()
        
        while (lines.hasNext()) {
            final String line = lines.next()
            if (line.startsWith("##")) {
                if (line != "## Unreleased") {
                    throw new IllegalArgumentException("First H2 in changelog must be 'Unreleased'")
                }
                break
            }
        }
        
        final Pattern pattern = Pattern.compile(
            "## ((?:0|[1-9]\\d*)\\.(?:0|[1-9]\\d*)\\.(?:0|[1-9]\\d*)(?:-(?:alpha|beta|pre|rc)\\.(?:0|[1-9]\\d*))?) \\[(\\d{4}-\\d{2}-\\d{2})]"
        )
        while (lines.hasNext()) {
            String line = lines.next()
            if (line.startsWith("##")) {
                final Matcher matcher = pattern.matcher(line)
                if (!matcher.matches()) {
                    throw new IllegalArgumentException(
                        "Second H2 in changelog must be a version and date of the form '<major>.<minecraft>.<minor>[-<pre>.<build>] \\[yyyy-MM-dd\\]'"
                    )
                }
                
                final String version = matcher.group(1)
                final String date = matcher.group(2)
                final String today = getUtcDateNow()
                
                if (date != today) {
                    return new VersionChangelist("${version}-dev", date, "")
                }
                
                final List<String> changelist = new ArrayList()
                while (lines.hasNext()) {
                    line = lines.next()
                    if (line.startsWith("##")) {
                        break
                    }
                    else if (!line.isBlank()) {
                        changelist.add(line)
                    }
                }
                
                return new VersionChangelist(version, date, String.join("\n", changelist))
            }
        }
        
        throw new IllegalArgumentException(
            "Changelog must contain H2 'Unreleased' followed by H2 with version and date"
        )
    }
    
    static record VersionChangelist(String version, String date, String changelist) {
    }
}
