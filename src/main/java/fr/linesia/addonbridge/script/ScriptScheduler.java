package fr.linesia.addonbridge.script;

import fr.linesia.addonbridge.Log;
import org.graalvm.polyglot.Value;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

public final class ScriptScheduler {

    private static final int JOB_STEPS_PER_TICK = 200;

    private final Log log;
    private final AtomicInteger nextHandle = new AtomicInteger(1);
    private final List<Job> jobs = new ArrayList<>();
    private final List<Job> pending = new ArrayList<>();
    private final java.util.Queue<Runnable> crossThread = new java.util.concurrent.ConcurrentLinkedQueue<>();
    private long tick;
    private boolean ticking;

    public ScriptScheduler(Log log) {
        this.log = log;
    }

    public long currentTick() {
        return tick;
    }

    public int run(Value callback) {
        return schedule(new Job(nextHandle.getAndIncrement(), callback, 0, -1, false));
    }

    public int runTimeout(Value callback, int delay) {
        return schedule(new Job(nextHandle.getAndIncrement(), callback, Math.max(0, delay), -1, false));
    }

    public int runInterval(Value callback, int period) {
        int interval = Math.max(1, period);
        return schedule(new Job(nextHandle.getAndIncrement(), callback, interval, interval, false));
    }

    public int runJob(Value generator) {
        return schedule(new Job(nextHandle.getAndIncrement(), generator, 0, -1, true));
    }

    public void clear(int handle) {
        for (Job job : jobs) {
            if (job.handle == handle) {
                job.cancelled = true;
            }
        }
        for (Job job : pending) {
            if (job.handle == handle) {
                job.cancelled = true;
            }
        }
    }

    public void cancelAll() {
        jobs.clear();
        pending.clear();
        crossThread.clear();
    }

    private int schedule(Job job) {
        (ticking ? pending : jobs).add(job);
        return job.handle;
    }

    public void submit(Runnable task) {
        crossThread.add(task);
    }

    public void tick() {
        tick++;
        Runnable queued;
        while ((queued = crossThread.poll()) != null) {
            try {
                queued.run();
            } catch (ScriptAbort abort) {
                throw abort;
            } catch (Throwable e) {
                log.warn("Error in a deferred script event", e);
            }
        }
        ticking = true;
        try {
            Iterator<Job> iterator = jobs.iterator();
            while (iterator.hasNext()) {
                Job job = iterator.next();
                if (job.cancelled) {
                    iterator.remove();
                    continue;
                }
                if (job.remaining-- > 0) {
                    continue;
                }
                boolean keep = execute(job);
                if (!keep) {
                    iterator.remove();
                } else {
                    job.remaining = job.period;
                }
            }
        } finally {
            ticking = false;
            jobs.addAll(pending);
            pending.clear();
        }
    }

    private boolean execute(Job job) {
        try {
            if (job.isGenerator) {
                return stepGenerator(job);
            }
            job.callback.executeVoid();
            return job.period >= 0;
        } catch (ScriptAbort abort) {
            throw abort;
        } catch (Throwable e) {
            log.warn("Error in a script task", e);
            return false;
        }
    }

    private boolean stepGenerator(Job job) {
        if (job.iterator == null) {
            Value candidate = job.callback;
            if (candidate.canExecute()) {
                candidate = candidate.execute();
            }
            job.iterator = candidate;
        }
        Value next = job.iterator.getMember("next");
        if (next == null || !next.canExecute()) {
            return false;
        }
        for (int step = 0; step < JOB_STEPS_PER_TICK; step++) {
            Value result = next.execute();
            Value done = result == null ? null : result.getMember("done");
            if (done != null && done.isBoolean() && done.asBoolean()) {
                return false;
            }
        }
        job.remaining = 0;
        return true;
    }

    private static final class Job {
        private final int handle;
        private final Value callback;
        private final int period;
        private final boolean isGenerator;
        private int remaining;
        private boolean cancelled;
        private Value iterator;

        private Job(int handle, Value callback, int delay, int period, boolean isGenerator) {
            this.handle = handle;
            this.callback = callback;
            this.remaining = delay;
            this.period = period;
            this.isGenerator = isGenerator;
        }
    }
}
