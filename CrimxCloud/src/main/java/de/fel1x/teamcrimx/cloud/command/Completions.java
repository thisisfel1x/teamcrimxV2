package de.fel1x.teamcrimx.cloud.command;

import de.fel1x.teamcrimx.cloud.CrimxCloud;
import de.fel1x.teamcrimx.cloud.server.CloudServer;
import de.fel1x.teamcrimx.cloud.task.Group;
import de.fel1x.teamcrimx.cloud.task.Task;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/** Candidates for tab completion */
final class Completions {

    private Completions() {
    }

    static List<String> tasks(CrimxCloud cloud) {
        return cloud.tasks().tasks().stream().map(Task::name).toList();
    }

    static List<String> groups(CrimxCloud cloud) {
        return cloud.tasks().groups().stream().map(Group::name).toList();
    }

    static List<String> servers(CrimxCloud cloud) {
        return cloud.servers().servers().stream().map(CloudServer::name).toList();
    }

    /** @return all {@code <prefix>/<name>} folders under {@code templates/} */
    static List<String> templates(CrimxCloud cloud) {
        Path root = cloud.directory().resolve("templates");
        List<String> result = new ArrayList<>();
        if (!Files.isDirectory(root)) {
            return result;
        }
        try (Stream<Path> prefixes = Files.list(root)) {
            for (Path prefix : prefixes.filter(Files::isDirectory).toList()) {
                try (Stream<Path> names = Files.list(prefix)) {
                    names.filter(Files::isDirectory)
                            .forEach(name -> result.add(prefix.getFileName() + "/" + name.getFileName()));
                }
            }
        } catch (IOException exception) {
            return result;
        }
        result.sort(String::compareTo);
        return result;
    }
}
