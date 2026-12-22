import org.gradle.api.DefaultTask
import org.gradle.api.GradleException
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.MapProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.Input
import org.gradle.api.tasks.Internal
import org.gradle.api.tasks.TaskAction
import org.gradle.api.tasks.UntrackedTask

import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.regex.Matcher
import java.util.regex.Pattern
import java.util.stream.Collectors
import java.util.stream.Stream

/**
 * Documentation gate.
 *
 * Fails the build on three kinds of rot in Markdown documentation:
 * <ol>
 *   <li>a relative link that does not resolve — {@code [text](../other.md)}, {@code [id]: other.md};</li>
 *   <li>a {@code docs/...} path mention in running text or inline code that does not resolve
 *       (the usual way plans, reviews and handoffs refer to conventions);</li>
 *   <li>a working-area document that breaks the naming rule {@code <JIRA-KEY>-plan.md},
 *       {@code <JIRA-KEY>-review.md} or {@code <JIRA-KEY>-handoff.md} in its own folder
 *       (a repeated document of the same ticket: {@code <JIRA-KEY>-review-2.md}).</li>
 * </ol>
 *
 * Not checked: fenced code blocks; link syntax shown inside inline code (an example is not a link);
 * URLs and in-page anchors. Folders listed in {@link #getTrackedOnlyRoots()} are checked for links
 * in git-tracked files only, because they hold per-clone working notes. A sub-folder that has an
 * index of its own (e.g. {@code ai/archive/}) is exempt from the naming rule.
 * Index warnings never fail the build.
 *
 * Helper methods are package-private on purpose: Gradle decorates the task type with a generated
 * subclass, and private methods of a Groovy task class are not reachable from it.
 */
@UntrackedTask(because = 'Reads git-tracked state and every Markdown file of the scanned folders; sub-second task')
abstract class CheckDocLinksTask extends DefaultTask {

    private static final Pattern FENCE = Pattern.compile('^\\s*(`{3,}|~{3,})')
    /** Inline code span — masked before links are detected. */
    private static final Pattern CODE_SPAN = Pattern.compile('`+[^`]*`+')
    private static final Pattern INLINE_LINK = Pattern.compile('\\]\\(([^)\\s]+)(?:\\s+"[^"]*")?\\)')
    private static final Pattern REFERENCE_LINK = Pattern.compile('^\\s*\\[[^\\]]+]:\\s*(\\S+)')
    /** Repository path mention, e.g. {@code docs/conventions/entity_code_convention.md}. */
    private static final Pattern PATH_MENTION = Pattern.compile('(?<![\\w./\\\\-])(docs/[\\w.\\-/]+)')
    private static final Pattern ROOT_RELATIVE_LINK = Pattern.compile('^docs/')
    private static final Pattern URL_SCHEME = Pattern.compile('^[a-zA-Z][a-zA-Z0-9+.\\-]*:')

    /** Repository-relative folders (or single documents) that are scanned completely. */
    @Input
    abstract ListProperty<String> getScannedRoots()

    /** Repository-relative folders that are scanned for git-tracked files only. */
    @Input
    abstract ListProperty<String> getTrackedOnlyRoots()

    /** Repository-relative targets that are known to be missing: reported, but tolerated. */
    @Input
    abstract ListProperty<String> getKnownMissing()

    /**
     * Index documents. Every {@code .md} file of the index folder must be mentioned by file name,
     * except files of a sub-folder that has an index of its own.
     */
    @Input
    abstract ListProperty<String> getIndexFiles()

    /** Repository-relative working areas whose documents follow the naming rule. */
    @Input
    abstract ListProperty<String> getWorkingAreas()

    /** Sub-folder of a working area mapped to its document type (the middle part of the file name). */
    @Input
    abstract MapProperty<String, String> getDocumentTypes()

    /** Ticket key the file name starts with, without anchors, e.g. {@code [A-Z]+-[0-9]+} for {@code TWINS-977}. */
    @Input
    abstract Property<String> getDocumentKeyPattern()

    @Internal
    abstract DirectoryProperty getRepoRoot()

    CheckDocLinksTask() {
        scannedRoots.convention(['docs', 'AGENTS.md'])
        trackedOnlyRoots.convention(['ai'])
        knownMissing.convention([])
        indexFiles.convention(['ai/README.md', 'ai/archive/README.md'])
        workingAreas.convention(['ai'])
        documentTypes.convention(['plans': 'plan', 'review': 'review', 'handoff': 'handoff'])
        documentKeyPattern.convention('[A-Z][A-Z0-9]+-[0-9]+')
    }

    @TaskAction
    void run() {
        Path root = repoRoot.get().asFile.toPath()
        Set<String> tolerated = knownMissing.get().collect { slash(it) } as Set
        List<Path> indexes = indexFiles.get().collect { root.resolve(it).normalize() }

        List<Path> files = new ArrayList<>()
        scannedRoots.get().each { files.addAll(markdownUnder(root.resolve(it))) }
        trackedOnlyRoots.get().each { files.addAll(trackedMarkdownUnder(root, it)) }

        List<String> broken = []
        List<String> toleratedHits = []
        int[] checked = new int[1]
        files.each { Path file -> checkFile(root, file, tolerated, broken, toleratedHits, checked) }
        List<String> misnamed = namingViolations(root, indexes)
        warnOnUnindexed(root, indexes)

        logger.lifecycle("checkDocLinks: {} file(s), {} reference(s) checked, {} broken, {} misnamed, {} known-missing tolerated",
                files.size(), checked[0], broken.size(), misnamed.size(), toleratedHits.size())

        List<String> problems = []
        if (!broken.isEmpty()) {
            problems.add("Documentation references files that do not exist (${broken.size()} reference(s)). "
                    + "Fix the path, or list the target in checkDocLinks.knownMissing if it is a deliberate gap:\n  "
                    + broken.join('\n  '))
        }
        if (!misnamed.isEmpty()) {
            problems.add("Working-area documents break the naming rule (${misnamed.size()} document(s)):\n  "
                    + misnamed.join('\n  '))
        }
        if (!problems.isEmpty()) {
            throw new GradleException(problems.join('\n\n'))
        }
    }

    void checkFile(Path root, Path file, Set<String> tolerated, List<String> broken,
                   List<String> toleratedHits, int[] checked) {
        String fenceMark = null   // "`" or "~" while inside a fenced code block
        int fenceLength = 0
        List<String> lines = Files.readAllLines(file, StandardCharsets.UTF_8)
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i)
            Matcher fence = FENCE.matcher(line)
            if (fenceMark != null) {
                boolean closes = fence.lookingAt() && fence.group(1).charAt(0) == fenceMark.charAt(0)
                        && fence.group(1).length() >= fenceLength && line.substring(fence.end()).trim().isEmpty()
                if (closes) {
                    fenceMark = null
                }
                continue
            }
            if (fence.lookingAt()) {
                fenceMark = fence.group(1)
                fenceLength = fenceMark.length()
                continue
            }

            // Rule 1: Markdown links (link syntax inside inline code is an example, not a link).
            String prose = CODE_SPAN.matcher(line).replaceAll(' ')
            Matcher link = INLINE_LINK.matcher(prose)
            while (link.find()) {
                checkLink(root, file, link.group(1), i + 1, tolerated, broken, toleratedHits, checked)
            }
            Matcher reference = REFERENCE_LINK.matcher(prose)
            if (reference.find()) {
                checkLink(root, file, reference.group(1), i + 1, tolerated, broken, toleratedHits, checked)
            }

            // Rule 2: repository path mentions in running text and inline code.
            String text = INLINE_LINK.matcher(line).replaceAll(' ')
            Matcher mention = PATH_MENTION.matcher(text)
            while (mention.find()) {
                // Trailing "." / "-" / "/" belongs to the sentence, not to the path.
                String path = mention.group(1).replaceAll('[./\\-]+$', '')
                report(root, file, path, path, i + 1, tolerated, broken, toleratedHits, checked)
            }
        }
    }

    void checkLink(Path root, Path file, String raw, int lineNo, Set<String> tolerated,
                   List<String> broken, List<String> toleratedHits, int[] checked) {
        String target = raw
        if (target.startsWith('<') && target.endsWith('>')) {
            target = target.substring(1, target.length() - 1)
        }
        if (target.isEmpty() || target.startsWith('#') || URL_SCHEME.matcher(target).find()) {
            return
        }
        int cut = target.length()
        int hash = target.indexOf('#')
        if (hash >= 0) {
            cut = Math.min(cut, hash)
        }
        int query = target.indexOf('?')
        if (query >= 0) {
            cut = Math.min(cut, query)
        }
        target = URLDecoder.decode(target.substring(0, cut), StandardCharsets.UTF_8)
        Path resolved
        if (target.startsWith('/')) {                       // site-absolute link: relative to the repository root
            resolved = root.resolve(target.substring(1))
        } else if (ROOT_RELATIVE_LINK.matcher(target).find()) {
            resolved = root.resolve(target)                 // docs/... links are written from the repository root
        } else {
            resolved = file.getParent().resolve(target)
        }
        report(root, file, target, resolved, lineNo, tolerated, broken, toleratedHits, checked)
    }

    void report(Path root, Path file, String shown, Object target, int lineNo, Set<String> tolerated,
                List<String> broken, List<String> toleratedHits, int[] checked) {
        checked[0]++
        Path resolved = target instanceof Path ? (Path) target : root.resolve(target.toString())
        if (Files.exists(resolved.normalize())) {
            return
        }
        String normalized = slash(root.relativize(resolved.normalize()).toString())
        String where = "${slash(root.relativize(file).toString())}:${lineNo} → ${shown}"
        if (tolerated.contains(normalized)) {
            toleratedHits.add(where)
        } else {
            broken.add(where)
        }
    }

    /**
     * Rule 3: working-area documents that break the naming rule:
     * {@code <JIRA-KEY>-<type>.md} in the folder of that type. A repeated document of the same ticket
     * and type (e.g. a second review) carries a number: {@code <JIRA-KEY>-review-2.md}.
     */
    List<String> namingViolations(Path root, List<Path> indexes) {
        Map<String, String> types = documentTypes.get()
        String typeNames = types.values().collect { type -> type }.sort().join('|')
        Pattern document = Pattern.compile('(' + documentKeyPattern.get() + ")-(${typeNames})(-[0-9]+)?")
        String expected = types.collect { folder, type -> "${folder}/<JIRA-KEY>-${type}.md" }.sort().join(' or ')
        List<String> violations = []
        workingAreas.get().each { String area ->
            Path areaPath = root.resolve(area)
            markdownUnder(areaPath).each { file ->
                Path relative = areaPath.relativize(file)
                String name = file.getFileName().toString()
                if (relative.getNameCount() == 1 && name == 'README.md') {
                    return                                     // the area's own index
                }
                Path first = areaPath.resolve(relative.getName(0))
                if (indexes.contains(first.resolve('README.md').normalize())) {
                    return                                     // sub-area with its own index (archive)
                }
                Matcher named = document.matcher(name.substring(0, name.length() - '.md'.length()))
                boolean ok = relative.getNameCount() == 2 && named.matches()
                        && types[relative.getName(0).toString()] == named.group(2)
                if (!ok) {
                    violations.add("${slash(root.relativize(file).toString())} → expected ${expected} under ${area}/")
                }
            }
        }
        violations
    }

    /** Warns about documents that their index file does not mention by file name. */
    void warnOnUnindexed(Path root, List<Path> indexes) {
        for (Path indexFile : indexes) {
            if (!Files.isRegularFile(indexFile)) {
                continue
            }
            Path folder = indexFile.getParent()
            String indexText = Files.readString(indexFile, StandardCharsets.UTF_8)
            List<String> unlisted = markdownUnder(folder)
                    .findAll { file -> file != indexFile && !hasOwnIndex(folder, file, indexes) }
                    .findAll { file -> !indexText.contains(file.getFileName().toString()) }
                    .collect { file -> slash(root.relativize(file).toString()) }
            if (!unlisted.isEmpty()) {
                logger.warn("checkDocLinks: {} document(s) are not mentioned in {}:\n  {}",
                        unlisted.size(), slash(root.relativize(indexFile).toString()), unlisted.join('\n  '))
            }
        }
    }

    /** True when a folder between {@code folder} (exclusive) and {@code file} has an index of its own. */
    boolean hasOwnIndex(Path folder, Path file, List<Path> indexes) {
        for (Path current = file.getParent(); current != null && current != folder && current.startsWith(folder)
             ; current = current.getParent()) {
            if (indexes.contains(current.resolve('README.md').normalize())) {
                return true
            }
        }
        return false
    }

    /** Every {@code .md} file below a folder — or the folder itself when it is a single document. */
    List<Path> markdownUnder(Path folder) {
        if (Files.isRegularFile(folder)) {
            return folder.getFileName().toString().endsWith('.md') ? [folder] : []
        }
        if (!Files.isDirectory(folder)) {
            return []
        }
        Stream<Path> stream = Files.walk(folder)
        try {
            return stream.filter { path -> Files.isRegularFile(path) && path.getFileName().toString().endsWith('.md') }
                    .sorted().collect(Collectors.toList())
        } finally {
            stream.close()
        }
    }

    /** Git-tracked {@code .md} files of a folder; every file on disk when git is unavailable. */
    List<Path> trackedMarkdownUnder(Path root, String folder) {
        try {
            Process process = new ProcessBuilder('git', 'ls-files', '-z', '--', folder)
                    .directory(root.toFile()).start()
            String output = process.getInputStream().getText(StandardCharsets.UTF_8.name())
            int exitCode = process.waitFor()
            if (exitCode != 0) {
                throw new IOException("git ls-files exited with code ${exitCode}")
            }
            return Arrays.stream(output.split('\u0000'))
                    .filter { name -> !name.isEmpty() && name.endsWith('.md') }
                    .map { name -> root.resolve(name) }
                    .filter { path -> Files.isRegularFile(path) }
                    .sorted().collect(Collectors.toList())
        } catch (IOException | InterruptedException e) {
            logger.warn("checkDocLinks: git is not available for '{}' ({}); scanning every file on disk", folder, e.message)
            return markdownUnder(root.resolve(folder))
        }
    }

    String slash(String path) {
        path.replace('\\', '/')
    }
}
