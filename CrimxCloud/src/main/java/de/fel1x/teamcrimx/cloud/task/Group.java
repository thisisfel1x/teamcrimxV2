package de.fel1x.teamcrimx.cloud.task;

import java.util.List;

/**
 * Templates several tasks share ({@code groups/<name>.yml}), copied before the templates of the
 * task. Group names also reach the plugins ({@code ServerInfo#groups}).
 */
public record Group(String name, List<String> templates) {

    public Group {
        templates = List.copyOf(templates);
    }
}
