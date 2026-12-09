package de.fel1x.teamcrimx.cloud.task;

import de.fel1x.teamcrimx.cloud.config.Yaml;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

/**
 * Tasks ({@code tasks/*.yml}) and groups ({@code groups/*.yml}). Files are read on start and
 * written on every change; names are case insensitive.
 */
public final class TaskRepository {

    private static final Logger LOGGER = LoggerFactory.getLogger(TaskRepository.class);

    private static final List<String> DEFAULT_TASKS =
            List.of("Proxy", "Lobby", "MlgWars", "Bingo", "BedWars", "ForceItemBattle", "Keksturm");
    private static final List<String> DEFAULT_GROUPS = List.of(Task.PAPER_GROUP);

    private final Path tasksFolder;
    private final Path groupsFolder;
    private final Map<String, Task> tasks = new ConcurrentHashMap<>();
    private final Map<String, Group> groups = new ConcurrentHashMap<>();
    private final List<Runnable> taskListeners = new CopyOnWriteArrayList<>();

    public TaskRepository(Path directory) {
        this.tasksFolder = directory.resolve("tasks");
        this.groupsFolder = directory.resolve("groups");
    }

    public void load() throws IOException {
        if (!Files.exists(this.tasksFolder) && !Files.exists(this.groupsFolder)) {
            this.writeDefaults();
        }
        Files.createDirectories(this.tasksFolder);
        Files.createDirectories(this.groupsFolder);
        for (Path file : yamlFiles(this.tasksFolder)) {
            String name = baseName(file);
            if (!Names.isValid(name)) {
                LOGGER.warn("Ignoring task file with invalid name: {}", file.getFileName());
                continue;
            }
            try {
                this.tasks.put(key(name), Task.fromYaml(name, Yaml.read(file)));
            } catch (IOException | RuntimeException exception) {
                LOGGER.error("Task {} could not be read", name, exception);
            }
        }
        for (Path file : yamlFiles(this.groupsFolder)) {
            String name = baseName(file);
            if (Names.isValid(name)) {
                Map<String, Object> map = Yaml.read(file);
                this.groups.put(key(name), new Group(name, Yaml.strings(map, "templates").stream().filter(Names::isValidTemplate).toList()));
            }
        }
        LOGGER.info("Loaded {} tasks and {} groups", this.tasks.size(), this.groups.size());
    }

    // first start: the tasks of the network (proxy, lobby, all games) and the shared group, ready to use
    private void writeDefaults() throws IOException {
        Files.createDirectories(this.tasksFolder);
        Files.createDirectories(this.groupsFolder);
        for (String task : DEFAULT_TASKS) {
            copyDefault("tasks/" + task + ".yml", this.tasksFolder.resolve(task + ".yml"));
        }
        for (String group : DEFAULT_GROUPS) {
            copyDefault("groups/" + group + ".yml", this.groupsFolder.resolve(group + ".yml"));
        }
        LOGGER.info("First start: created the tasks {} and the groups {}", DEFAULT_TASKS, DEFAULT_GROUPS);
    }

    private static void copyDefault(String resource, Path target) throws IOException {
        try (java.io.InputStream in = TaskRepository.class.getResourceAsStream("/defaults/" + resource)) {
            if (in == null) {
                throw new IOException("Default file missing in the jar: " + resource);
            }
            Files.copy(in, target);
        }
    }

    /** All templates used by tasks and groups */
    public java.util.Set<String> usedTemplates() {
        java.util.Set<String> templates = new java.util.TreeSet<>();
        this.tasks.values().forEach(task -> templates.addAll(task.templates()));
        this.groups.values().forEach(group -> templates.addAll(group.templates()));
        return templates;
    }

    /** Called after a task was saved or deleted, e.g. to push maintenance to the proxies */
    public void addTaskListener(Runnable listener) {
        this.taskListeners.add(listener);
    }

    // ---------------------------------------------------------------- tasks

    public @Nullable Task task(String name) {
        return this.tasks.get(key(name));
    }

    public List<Task> tasks() {
        return this.tasks.values().stream().sorted(Comparator.comparing(Task::name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    public void save(Task task) throws IOException {
        Yaml.write(this.tasksFolder.resolve(task.name() + ".yml"), task.toYaml());
        this.tasks.put(key(task.name()), task);
        this.taskListeners.forEach(Runnable::run);
    }

    public boolean delete(String name) throws IOException {
        Task task = this.tasks.remove(key(name));
        if (task == null) {
            return false;
        }
        Files.deleteIfExists(this.tasksFolder.resolve(task.name() + ".yml"));
        this.taskListeners.forEach(Runnable::run);
        return true;
    }

    // ---------------------------------------------------------------- groups

    public @Nullable Group group(String name) {
        return this.groups.get(key(name));
    }

    public List<Group> groups() {
        return this.groups.values().stream().sorted(Comparator.comparing(Group::name, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    public void save(Group group) throws IOException {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("templates", new ArrayList<>(group.templates()));
        Yaml.write(this.groupsFolder.resolve(group.name() + ".yml"), map);
        this.groups.put(key(group.name()), group);
    }

    public boolean deleteGroup(String name) throws IOException {
        Group group = this.groups.remove(key(name));
        if (group == null) {
            return false;
        }
        Files.deleteIfExists(this.groupsFolder.resolve(group.name() + ".yml"));
        return true;
    }

    /** @return the templates of the groups and then of the task, each once, in copy order */
    public List<String> templatesOf(Task task) {
        Set<String> templates = new LinkedHashSet<>();
        for (String groupName : task.groups()) {
            Group group = this.group(groupName);
            if (group != null) {
                templates.addAll(group.templates());
            }
        }
        templates.addAll(task.templates());
        return List.copyOf(templates);
    }

    // ---------------------------------------------------------------- helper

    private static String key(String name) {
        return name.toLowerCase(Locale.ROOT);
    }

    private static List<Path> yamlFiles(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".yml")).toList();
        }
    }

    private static String baseName(Path file) {
        String name = file.getFileName().toString();
        return name.substring(0, name.length() - ".yml".length());
    }
}
