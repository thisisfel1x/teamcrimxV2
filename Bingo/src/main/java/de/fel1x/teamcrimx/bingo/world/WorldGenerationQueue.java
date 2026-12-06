package de.fel1x.teamcrimx.bingo.world;

import de.fel1x.teamcrimx.crimxpaper.util.Tasks;
import org.bukkit.World;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;

/**
 * Generates the worlds of all matches of the server one after another: two generations at the
 * same time would slow down both and the matches that already play. Main thread only.
 */
public final class WorldGenerationQueue {

    private record Job(GameWorld world, CompletableFuture<World> future) {
    }

    private final Deque<Job> waiting = new ArrayDeque<>();
    private @Nullable Job running;

    /**
     * @return completes on the main thread once the world is generated
     */
    public CompletableFuture<World> submit(GameWorld world) {
        Job job = new Job(world, new CompletableFuture<>());
        this.waiting.add(job);
        this.next();
        return job.future();
    }

    /**
     * Removes the world from the queue or stops its generation, then discards it.
     */
    public void cancel(GameWorld world) {
        this.waiting.removeIf(job -> {
            if (job.world() == world) {
                job.future().completeExceptionally(new CancellationException("Generation cancelled"));
                return true;
            }
            return false;
        });
        world.discard();
        if (this.running != null && this.running.world() == world) {
            this.running = null;
            this.next();
        }
    }

    /**
     * @return 0 while the world is generated, its place in the queue (from 1) while it waits, -1 if unknown
     */
    public int position(GameWorld world) {
        if (this.running != null && this.running.world() == world) {
            return 0;
        }
        List<Job> jobs = new ArrayList<>(this.waiting);
        for (int i = 0; i < jobs.size(); i++) {
            if (jobs.get(i).world() == world) {
                return i + 1;
            }
        }
        return -1;
    }

    private void next() {
        if (this.running != null) {
            return;
        }
        Job job = this.waiting.poll();
        if (job == null) {
            return;
        }
        this.running = job;
        CompletableFuture<World> generation;
        try {
            generation = job.world().createAndPregenerate();
        } catch (RuntimeException exception) {
            generation = CompletableFuture.failedFuture(exception);
        }
        generation.whenComplete((world, throwable) -> Tasks.sync(() -> {
            if (this.running == job) {
                this.running = null;
            }
            if (throwable != null) {
                job.future().completeExceptionally(throwable);
            } else {
                job.future().complete(world);
            }
            this.next();
        }));
    }
}
