---
summary: Spring lets you move work off the request thread with @Async and run it on a timer with @Scheduled. You will learn how both work through proxies and thread pools, what Spring Boot configures for you, how cron, fixedDelay and fixedRate differ, how to carry request context into background threads, and why every instance in a cluster runs your scheduled jobs.
difficulty: intermediate
minutes: 60
objectives:
  - Explain how @EnableAsync turns an @Async method call into a task submitted to an executor
  - Debug @Async and @Scheduled methods that silently run on the wrong thread or not at all
  - Choose between cron, fixedDelay and fixedRate, and predict when each run starts
  - Configure Spring Boot's auto-configured TaskExecutor and TaskScheduler and explain their defaults
  - Propagate MDC, security and tracing context to background threads with a TaskDecorator
  - Design scheduled jobs that run once per cluster rather than once per instance
---

## Introduction

Not all work belongs in the request a user is waiting on. When someone signs up, they need the "account created" response in milliseconds; the welcome email, the analytics event and the thumbnail generation can happen a moment later on another thread. Other work has no request at all: every night at 02:00 the expired sessions must be deleted, and every 30 seconds the outbox table must be polled for events to publish.

Spring covers both needs with two annotations. **`@Async`** runs a method on a background thread, so the caller returns immediately. **`@Scheduled`** runs a method on a timer: at fixed intervals or according to a cron expression. Both are switched on with an `@Enable...` annotation, both are implemented with proxies or post-processors, and both run on thread pools that Spring Boot configures for you.

The annotations look trivial, which is why they cause so many production bugs: an `@Async` method that runs synchronously because it was called from the same class, a request ID that disappears from the logs of background work, a scheduled job that ran three times because the service has three replicas, a queue of 50,000 pending tasks because the default pool is unbounded. This lesson explains each mechanism well enough that those bugs become predictable.

## Before you start

- [[c3-executors]] and [[c3-thread-pools]] — `@Async` and `@Scheduled` are thin layers over executors; core size, queue and rejection matter here.
- [[c3-scheduled-executor]] — `ScheduledExecutorService` provides the fixed-rate and fixed-delay semantics Spring uses.
- [[c5-proxies]] and [[c5-self-invocation]] — `@Async` is applied by a proxy, and inherits the proxy's limits.
- [[c3-threadlocal]] — context such as MDC and the security context lives in thread-locals, which do not follow work to another thread.
- [[c6-auto-configuration]] — Boot's executor and scheduler beans back off when you define your own.

## The intuition

Picture a restaurant. The waiter (the request thread) takes your order and must get back to the dining room quickly. Rather than cook the meal, the waiter clips the ticket to the kitchen rail (submits a task to a queue), and one of the cooks (pool threads) picks it up. That is `@Async`: hand off, do not wait.

The kitchen also has a wall clock and a list: "check the fridge temperature every 15 minutes", "clean the grill at closing time". A designated cook (the scheduler thread) watches the clock and does those jobs. That is `@Scheduled`.

Two features of the analogy carry over exactly. First, the ticket only reaches the kitchen if it goes through the rail; if the waiter cooks the meal personally, it happens at the table, and the customer waits. That is self-invocation. Second, if the restaurant opens three branches with the same wall list, the fridge gets checked in all three; with servers, that becomes three copies of a job that should run once.

## @EnableAsync & @Async {#c6-enable-async}

`@Async` marks a method whose calls should run **asynchronously**: the caller submits the work to a thread pool and continues without waiting. It only works once asynchronous processing is switched on with **`@EnableAsync`** on a configuration class. Without `@EnableAsync`, the annotation is ignored and the method runs on the caller's thread, with no warning.

```java title="AsyncConfig.java and WelcomeMailer.java"
import java.util.concurrent.CompletableFuture;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.stereotype.Service;

@Configuration
@EnableAsync
class AsyncConfig {}

@Service
public class WelcomeMailer {

    @Async
    public void sendWelcome(String email) {
        // runs on a pool thread such as "task-1"; the caller has already returned
        mailClient.send(email, "Welcome!");
    }

    @Async
    public CompletableFuture<Integer> countUnread(long userId) {
        return CompletableFuture.completedFuture(inbox.unread(userId));
    }
}
```

These are fragments of a Spring Boot application (`mailClient` and `inbox` are other beans). `@EnableAsync` registers a bean post-processor that wraps every bean with `@Async` methods in a **proxy**. When a controller calls `welcomeMailer.sendWelcome(email)`, it is really calling the proxy, which packages the call as a task and submits it to a `TaskExecutor`, then returns at once.

### Return types

An `@Async` method may return:

| Return type | What the caller gets | Errors |
|---|---|---|
| `void` | Nothing; fire and forget | Sent to the `AsyncUncaughtExceptionHandler`, which by default only logs them |
| `CompletableFuture<T>` | A future completed when the method finishes | The future completes exceptionally |
| `Future<T>` | A plain future | Thrown from `get()` as `ExecutionException` |

Notice what the `countUnread` method does: it computes the value *inside* the async method and wraps it with `CompletableFuture.completedFuture`. The proxy returns its own future to the caller immediately and completes it with your value once the method finishes on the pool thread. Any other return type (such as `Integer`) cannot work: the caller would need the value before it exists, so Spring returns `null` to the caller for non-future types. `ListenableFuture` was deprecated in Spring Framework 6.0 in favour of `CompletableFuture`.

With `void` methods, an exception has nowhere to go: the caller is gone. Spring hands it to the `AsyncUncaughtExceptionHandler`. The default, `SimpleAsyncUncaughtExceptionHandler`, logs it at error level. To alert or record failures, implement `AsyncConfigurer` and return your own handler from `getAsyncUncaughtExceptionHandler()`.

### Which executor runs it

`@Async` with no value uses the default executor. In a plain Spring application, Spring looks for a unique `TaskExecutor` bean, or an `Executor` bean named `taskExecutor`, and falls back to `SimpleAsyncTaskExecutor` (which starts a new thread per task) if it finds neither. In Spring Boot, the default is the auto-configured `applicationTaskExecutor` described in [[c6-task-executor-auto-config]]. `@Async("reportExecutor")` names a specific executor bean, which is how you isolate slow work (report generation) from fast work (sending emails) so one cannot starve the other.

### When to use it

`@Async` suits short, self-contained work whose failure does not affect the response: notifications, cache warming, non-critical audit writes. It is **not durable**: tasks live in memory, so a deployment or crash loses every queued task. Work that must happen (charging a customer, publishing an event that other systems depend on) belongs in a durable queue or an outbox table, not an in-memory pool.

## @Async Proxy & Self-Invocation {#c6-async-proxy-boundary}

The **proxy boundary** is the line between code that calls a bean *through* its Spring proxy and code that calls it *directly*. `@Async` only takes effect on the first kind of call. A method in the same class calling an `@Async` method uses `this`, which is the raw object, not the proxy, so the call runs synchronously on the caller's thread. This is **self-invocation**, the same limit that affects `@Transactional` ([[c5-self-invocation]]).

The program below reproduces the mechanism without Spring: a JDK dynamic proxy that submits `generate()` to an executor, just as `@Async`'s proxy does.

```java title="ProxyDemo.java"
import java.lang.reflect.Proxy;
import java.util.concurrent.*;

public class ProxyDemo {
    interface ReportService {
        void generate();      // pretend this is annotated @Async
        void generateAll();   // calls generate() on "this"
    }

    static class ReportServiceImpl implements ReportService {
        public void generate() {
            System.out.println("generate on " + Thread.currentThread().getName());
        }
        public void generateAll() {
            System.out.println("generateAll on " + Thread.currentThread().getName());
            generate();   // self-invocation: goes straight to this object, not the proxy
        }
    }

    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newSingleThreadExecutor(r -> new Thread(r, "task-1"));
        ReportService target = new ReportServiceImpl();
        // A hand-made version of what @Async's proxy does: hand the call to an executor
        ReportService proxy = (ReportService) Proxy.newProxyInstance(
                ReportService.class.getClassLoader(),
                new Class<?>[] {ReportService.class},
                (p, method, a) -> {
                    if (method.getName().equals("generate")) {
                        pool.submit(() -> method.invoke(target, a));
                        return null;
                    }
                    return method.invoke(target, a);
                });

        System.out.println("-- caller -> proxy.generate()");
        proxy.generate();
        Thread.sleep(100);
        System.out.println("-- caller -> proxy.generateAll()");
        proxy.generateAll();
        pool.shutdown();
        pool.awaitTermination(1, TimeUnit.SECONDS);
    }
}
```

```output
-- caller -> proxy.generate()
generate on task-1
-- caller -> proxy.generateAll()
generateAll on main
generate on main
```

The first call goes through the proxy, which sees `generate` and submits it, so it runs on `task-1`. The second call also goes through the proxy, but `generateAll` is not intercepted, so the proxy invokes it directly on the target. Inside `generateAll`, the call `generate()` means `this.generate()`, and `this` is `ReportServiceImpl`, which has no idea a proxy exists. The "async" method runs on `main`. Spring's proxy works the same way, whether it is a JDK proxy or a CGLIB subclass ([[c5-jdk-vs-cglib]]): a CGLIB subclass overrides the method, but `this` inside the target still refers to the target instance, not the proxy.

### What else the proxy cannot intercept

The same reasoning explains the other rules. A **`private`** method cannot be overridden, and an interface proxy only exposes interface methods, so `@Async` on it has no effect. A **`final`** method cannot be overridden by CGLIB ([[c5-final-methods-aop]]). A **`static`** method belongs to no instance. And an object you create with `new` was never wrapped, so none of its annotations apply.

### Fixes

The clean fix is to **move the async method to another bean** and inject it, so every call crosses a proxy:

```java title="Split into two beans (fragment)"
@Service
class ReportFacade {
    private final ReportWorker worker;
    ReportFacade(ReportWorker worker) { this.worker = worker; }

    void generateAll(List<Long> ids) {
        ids.forEach(worker::generate);   // each call goes through the proxy
    }
}

@Service
class ReportWorker {
    @Async
    public void generate(long id) { /* ... */ }
}
```

Alternatives exist: injecting the bean into itself lazily (`@Lazy` self-injection), `AopContext.currentProxy()` with `exposeProxy = true` ([[c5-expose-proxy]]), or AspectJ weaving mode (`@EnableAsync(mode = AdviceMode.ASPECTJ)`), which modifies the bytecode so self-calls are intercepted too. All three are harder to read than splitting the bean, and the split usually reflects a real difference in responsibility.

> [!MISTAKE] @Async and @Transactional on the same method
> An `@Async` method runs on a new thread, so it never joins the caller's transaction: transactions are bound to the thread. If the async method needs one, annotate it with `@Transactional` too (it will start its own). And if the caller passes an entity ID to an async method right after saving, the caller's transaction may not have committed yet, so the async thread can fail to find the row. Trigger such work after commit, for example with `@TransactionalEventListener`.

## @EnableScheduling & @Scheduled {#c6-enable-scheduling}

**`@Scheduled`** marks a method that Spring should call repeatedly on a timer, with no caller at all. Scheduling is switched on with **`@EnableScheduling`** on a configuration class, which registers `ScheduledAnnotationBeanPostProcessor`. At startup, that post-processor scans every bean for `@Scheduled` methods and registers each one with a `TaskScheduler`. As with `@EnableAsync`, forgetting the enable annotation means the method is simply never called.

```java title="Cleanup jobs (fragment)"
import java.util.concurrent.TimeUnit;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Configuration
@EnableScheduling
class SchedulingConfig {}

@Component
class SessionCleanup {

    @Scheduled(cron = "0 0 2 * * *", zone = "Europe/London")
    void deleteExpiredSessions() {
        sessionRepository.deleteExpired();
    }

    @Scheduled(fixedDelay = 30, timeUnit = TimeUnit.SECONDS, initialDelay = 10)
    void publishOutbox() {
        outboxPublisher.publishPending();
    }
}
```

The first job runs at 02:00:00 every day in London time; the second runs 10 seconds after startup and then 30 seconds after each previous run finishes. The exact semantics of `cron`, `fixedDelay` and `fixedRate` are the subject of [[c6-cron-fixed-delay-rate]].

### Rules for scheduled methods

A `@Scheduled` method takes **no arguments**, because there is no caller to supply them. It should return `void`; any returned value is ignored (Spring Framework 6.1 added support for reactive return types such as `Mono`, which it subscribes to). Unlike `@Async`, `@Scheduled` is not applied by a proxy around calls: the post-processor registers the method itself, so self-invocation is not the concern here. The method can even be package-private, as above.

Intervals can come from configuration, which lets each environment tune them without a rebuild:

```java title="Externalised schedule (fragment)"
@Scheduled(fixedDelayString = "${outbox.poll-interval:PT30S}")
void publishOutbox() { /* ... */ }

@Scheduled(cron = "${cleanup.cron:0 0 2 * * *}")
void cleanup() { /* ... */ }
```

The `...String` variants accept placeholders and, for delays and rates, either milliseconds or an ISO-8601 duration such as `PT30S`. The special cron value `"-"` disables a trigger, which is handy for turning a job off in one environment (`cleanup.cron=-`).

### Errors

If a scheduled method throws, Spring's default error handler for repeating tasks **logs the exception and keeps the schedule**: the next run happens as planned. That is usually what you want, but it means a job can fail every 30 seconds for weeks with only log lines to show for it. Catch, count and alert on failures inside important jobs, or register a custom `ErrorHandler` on the scheduler.

## Cron, fixedDelay & fixedRate {#c6-cron-fixed-delay-rate}

A `@Scheduled` method needs exactly one kind of **trigger**, the rule that decides when the next run starts. Spring offers three: **`fixedDelay`** waits a set time after the previous run *ends*; **`fixedRate`** starts runs at a set interval measured between *starts*; **`cron`** starts runs at calendar times described by a cron expression. Choosing between them is mostly about what should happen when a run is slow.

### fixedDelay versus fixedRate

The difference shows up as soon as the job takes noticeable time. This program uses the JDK's `ScheduledExecutorService`, which provides the same two semantics Spring builds on: a job that takes 300 ms, scheduled every 1000 ms.

```java title="RateDelayDemo.java"
import java.util.concurrent.*;

public class RateDelayDemo {
    public static void main(String[] args) throws Exception {
        run("fixedRate ", true);
        run("fixedDelay", false);
    }

    static void run(String label, boolean rate) throws Exception {
        ScheduledExecutorService ses = Executors.newSingleThreadScheduledExecutor();
        long t0 = System.nanoTime();
        CountDownLatch done = new CountDownLatch(4);
        StringBuilder starts = new StringBuilder();
        Runnable job = () -> {
            long ms = (System.nanoTime() - t0) / 1_000_000;
            starts.append(Math.round(ms / 100.0) * 100).append(' ');
            try { Thread.sleep(300); } catch (InterruptedException e) { return; }
            done.countDown();
        };
        // period 1000 ms, job takes 300 ms
        if (rate) ses.scheduleAtFixedRate(job, 0, 1000, TimeUnit.MILLISECONDS);
        else ses.scheduleWithFixedDelay(job, 0, 1000, TimeUnit.MILLISECONDS);
        done.await();
        ses.shutdownNow();
        System.out.println(label + " starts (ms): " + starts.toString().trim());
    }
}
```

```output
fixedRate  starts (ms): 0 1000 2000 3000
fixedDelay starts (ms): 0 1300 2600 3900
```

Start times are rounded to the nearest 100 ms because exact timings depend on the machine and scheduler; the pattern is what matters. With **fixed rate**, runs start every 1000 ms regardless of duration: the period is measured start to start. With **fixed delay**, each run starts 1000 ms after the previous one finished, so the cycle is duration plus delay, 1300 ms.

What if the job takes *longer* than the rate, say 1500 ms with `fixedRate = 1000`? Runs of the same task never overlap: the scheduler waits for the current run to finish, then starts the overdue one immediately. A job that is consistently slower than its rate therefore runs back to back with no pause, and if it was slow because the database was struggling, it keeps the database struggling. **`fixedDelay` is the safer default** for polling and batch work, because it always leaves a gap. Use `fixedRate` when the start times matter, such as sampling a metric every 10 seconds, and the job is reliably faster than its period. (Overlapping runs *can* happen if you combine `@Scheduled` with `@Async`, because each trigger then only submits a task to another pool.)

`initialDelay` delays the first run after startup, which avoids every job firing while the application is still warming up. `timeUnit` (Spring Framework 5.3+) changes the unit of all three numeric attributes from the default of milliseconds.

### Cron expressions

A **cron expression** describes calendar times. Spring's format has **six fields**, starting with seconds, unlike the five-field Unix `crontab`:

```text title="Spring cron fields"
 ┌───────────── second (0-59)
 │ ┌─────────── minute (0-59)
 │ │ ┌───────── hour (0-23)
 │ │ │ ┌─────── day of month (1-31)
 │ │ │ │ ┌───── month (1-12 or JAN-DEC)
 │ │ │ │ │ ┌─── day of week (0-7 or MON-SUN; 0 and 7 are Sunday)
 * * * * * *
```

| Expression | Meaning |
|---|---|
| `0 0 2 * * *` | 02:00:00 every day |
| `0 */15 * * * *` | Every 15 minutes, on the quarter hour |
| `0 0 9-17 * * MON-FRI` | On the hour, 09:00 to 17:00, weekdays |
| `0 0 0 L * *` | Midnight on the last day of each month |
| `@daily` | Macro for `0 0 0 * * *` (also `@hourly`, `@weekly`, `@monthly`, `@yearly`) |

The `L`, `W` and `#` specials and the macros arrived with Spring Framework 5.3's rewritten cron parser. Copying a five-field expression from a Unix crontab fails at startup with an error about the number of fields, which at least makes the mistake visible.

Cron jobs run in the server's default time zone unless you set `zone`. Production servers usually run in UTC, so "02:00" in code may be 03:00 for your users in summer. Daylight-saving transitions add a sharper edge: in a zone that skips 02:00–03:00 one night a year, a job scheduled at `0 30 2 * * *` has no matching time that night. Run maintenance jobs in UTC, or at times that exist every day in the chosen zone.

| Trigger | Measures | Slow run causes | Good for |
|---|---|---|---|
| `fixedDelay` | End to next start | The schedule shifts later | Polling, batches, anything that loads a shared resource |
| `fixedRate` | Start to start | Back-to-back catch-up runs | Regular sampling of fast operations |
| `cron` | Wall-clock times | A late run; runs do not overlap | Business times: nightly, hourly, end of month |

## TaskExecutor Auto-configuration {#c6-task-executor-auto-config}

**`TaskExecutor`** is Spring's executor abstraction (it extends `java.util.concurrent.Executor`). Spring Boot **auto-configures** one for you: a `ThreadPoolTaskExecutor` registered under the bean name `applicationTaskExecutor` (with `taskExecutor` as an alias). It is used by `@Async`, by Spring MVC for asynchronous request processing (`Callable` return values), and by other components that need a general-purpose pool. Knowing its defaults matters, because they are tuned for "works out of the box", not for production load.

### The defaults

| Property (`spring.task.execution.*`) | Default | Effect |
|---|---|---|
| `pool.core-size` | `8` | Threads kept alive |
| `pool.max-size` | `Integer.MAX_VALUE` | Ceiling on threads |
| `pool.queue-capacity` | `Integer.MAX_VALUE` (unbounded) | Waiting tasks |
| `pool.keep-alive` | `60s` | Idle time before extra threads die |
| `thread-name-prefix` | `task-` | Threads appear as `task-1`, `task-2`, ... in logs |

The interaction between these rows is the classic `ThreadPoolExecutor` trap ([[c3-threadpoolexecutor]]): a pool creates threads beyond the core size **only when the queue is full**. With an unbounded queue the queue never fills, so the pool never grows past 8 threads, whatever `max-size` says. Under a burst, tasks pile up in memory and wait. That is safe for light use but hides overload: nothing fails, latency just grows, and a crash loses everything in the queue.

For production, bound the queue and decide what happens when it fills:

```yaml title="application.yml"
spring:
  task:
    execution:
      thread-name-prefix: async-
      pool:
        core-size: 8
        max-size: 32
        queue-capacity: 500
      shutdown:
        await-termination: true
        await-termination-period: 30s
```

Now a burst first fills 8 threads, then queues up to 500 tasks, then grows to 32 threads, and beyond that the executor rejects work (by default with `TaskRejectedException`, which the `@Async` caller receives). The `shutdown` properties make the application wait up to 30 seconds for running and queued tasks during shutdown, instead of dropping them.

### Virtual threads

With Java 21 and Spring Boot 3.2+, setting `spring.threads.virtual.enabled=true` changes the auto-configured executor to a `SimpleAsyncTaskExecutor` that starts a **virtual thread** per task ([[c6-virtual-threads-boot]]). There is no pool to size, so the `pool.*` properties no longer apply. Virtual threads remove the thread limit but not the downstream limit: 10,000 concurrent tasks each opening a database connection will still exhaust a 20-connection pool. Limit concurrency where the scarce resource is (connection pools, semaphores, rate limiters).

### Backing off and customising

Like most auto-configuration, the executor **backs off** when you define your own. In Spring Boot 3.x up to 3.4, defining any bean of type `Executor` made Boot skip `applicationTaskExecutor`, which surprised teams who defined an unrelated executor and silently lost the auto-configured one (and with it, the pool that MVC async processing used). Boot 3.5 changed this rule, so check the release notes for your version before relying on either behaviour. If you need several executors, a clear approach is to keep Boot's for general use and declare extra ones with explicit names for `@Async("name")`.

To adjust the auto-configured executor without replacing it, use properties or a `ThreadPoolTaskExecutorCustomizer` bean. To build your own executor with the same defaults and properties applied, inject the auto-configured **`ThreadPoolTaskExecutorBuilder`** (Boot 3.2+, replacing `TaskExecutorBuilder`).

## TaskScheduler Auto-configuration {#c6-task-scheduler-auto-config}

**`TaskScheduler`** is Spring's abstraction for running tasks at future times or periodically. When scheduling is enabled with `@EnableScheduling`, Spring Boot **auto-configures** a `ThreadPoolTaskScheduler` (bean name `taskScheduler`) that runs every `@Scheduled` method. Its single most important default is easy to miss: the pool has **one thread**.

| Property (`spring.task.scheduling.*`) | Default | Effect |
|---|---|---|
| `pool.size` | `1` | Threads available to run scheduled tasks |
| `thread-name-prefix` | `scheduling-` | Threads appear as `scheduling-1` in logs |
| `shutdown.await-termination` | `false` | Whether shutdown waits for running tasks |

### Why one thread matters

With one thread, **all scheduled jobs in the application share it**. If the nightly report takes 20 minutes, the outbox poller that should run every 30 seconds does not run at all during those 20 minutes; its runs pile up and fire late. Nothing is logged, because nothing failed. This is the scheduled-task version of thread-pool starvation ([[c3-thread-pool-starvation]]).

| Time | `scheduling-1` is running | Outbox poller (every 30 s) |
|---|---|---|
| 02:00:00 | Nightly report starts | Due at 02:00:10, waits |
| 02:00:10 | Nightly report | Overdue |
| 02:20:00 | Report finishes, poller runs | Runs 20 minutes late |
| 02:20:01 | Poller | Back to normal |

There are two fixes. Raise `spring.task.scheduling.pool.size` so independent jobs can run concurrently (each job still never overlaps itself). Or keep scheduled methods short: let the trigger hand long work to the task executor, so the scheduler thread is free again within milliseconds. The second design is often better, because it also makes long jobs observable as executor tasks.

With `spring.threads.virtual.enabled=true` (Boot 3.2+), Boot configures a `SimpleAsyncTaskScheduler` instead, which runs each scheduled task on its own virtual thread, removing the shared-thread bottleneck.

### Backing off

Boot only creates its scheduler when scheduling is enabled and you have not defined a `TaskScheduler` or `ScheduledExecutorService` bean of your own. For finer control without replacing it, use properties, a `ThreadPoolTaskSchedulerCustomizer`, or the auto-configured `ThreadPoolTaskSchedulerBuilder` (Boot 3.2+). You can also implement `SchedulingConfigurer` to register tasks programmatically, which is useful when the schedule comes from a database rather than from annotations.

## TaskDecorator & Context Propagation {#c6-task-context-propagation}

A **`TaskDecorator`** is a hook that wraps every task an executor runs. It has one method, `Runnable decorate(Runnable runnable)`, and its main use is **context propagation**: copying thread-bound context from the thread that submits a task to the thread that runs it. Without it, background work loses the request ID in its logs, the logged-in user, and the trace it belongs to.

### Why context is lost

Much of an application's request context lives in `ThreadLocal` variables ([[c3-threadlocal]]): SLF4J's MDC (Mapped Diagnostic Context, which puts a request ID on every log line, see [[c6-mdc-correlation]]), Spring Security's `SecurityContextHolder`, Spring's `RequestContextHolder`, and the current tracing span. A thread-local value belongs to one thread. When `@Async` moves work to `task-3`, that thread has its own, empty values, or worse, leftovers from whatever task it ran before.

The program below shows the loss and the fix with a plain executor. `COPY_REQUEST_ID` has exactly the shape of Spring's `TaskDecorator`.

```java title="DecoratorDemo.java"
import java.util.concurrent.*;
import java.util.function.UnaryOperator;

public class DecoratorDemo {
    static final ThreadLocal<String> REQUEST_ID = new ThreadLocal<>();

    // Same shape as Spring's TaskDecorator: Runnable decorate(Runnable)
    static final UnaryOperator<Runnable> COPY_REQUEST_ID = task -> {
        String captured = REQUEST_ID.get();          // runs on the submitting thread
        return () -> {
            REQUEST_ID.set(captured);                // runs on the worker thread
            try { task.run(); } finally { REQUEST_ID.remove(); }
        };
    };

    public static void main(String[] args) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(1, r -> new Thread(r, "task-1"));
        REQUEST_ID.set("req-7f3a");
        Runnable work = () -> System.out.println(Thread.currentThread().getName()
                + " sees requestId=" + REQUEST_ID.get());

        System.out.println("main sees requestId=" + REQUEST_ID.get());
        pool.submit(work).get();
        pool.submit(COPY_REQUEST_ID.apply(work)).get();
        pool.submit(work).get();   // the decorator cleaned up, so nothing leaks into reuse
        pool.shutdown();
    }
}
```

```output
main sees requestId=req-7f3a
task-1 sees requestId=null
task-1 sees requestId=req-7f3a
task-1 sees requestId=null
```

The key detail is *where* each line of the decorator runs. `decorate` is called on the submitting thread, at submission time, so `REQUEST_ID.get()` captures the caller's value. The returned `Runnable` runs later on the worker, where it installs the captured value, runs the real task, and **removes the value in `finally`**. Without that cleanup, the pool thread would keep `req-7f3a` and the next unrelated task would log with the wrong request ID, which is more misleading than logging none.

### In Spring

The Spring version of the same decorator for MDC:

```java title="MdcTaskDecorator.java"
import java.util.Map;
import org.slf4j.MDC;
import org.springframework.core.task.TaskDecorator;
import org.springframework.stereotype.Component;

@Component
public class MdcTaskDecorator implements TaskDecorator {
    @Override
    public Runnable decorate(Runnable task) {
        Map<String, String> context = MDC.getCopyOfContextMap();   // caller's thread
        return () -> {
            Map<String, String> previous = MDC.getCopyOfContextMap();
            if (context != null) MDC.setContextMap(context); else MDC.clear();
            try {
                task.run();
            } finally {                                              // worker's thread
                if (previous != null) MDC.setContextMap(previous); else MDC.clear();
            }
        };
    }
}
```

Spring Boot applies a single `TaskDecorator` bean to the auto-configured `applicationTaskExecutor`, so declaring the bean is enough. For a hand-built `ThreadPoolTaskExecutor`, call `setTaskDecorator(...)`. If you need several decorators, combine them into one (Spring Framework 6.2 adds `CompositeTaskDecorator`).

You rarely need to hand-write decorators for every kind of context. Spring Framework 6.1 provides **`ContextPropagatingTaskDecorator`**, which uses Micrometer's context-propagation library to capture and restore every registered thread-local accessor, including the tracing context and MDC when Micrometer Tracing is present. For the security context, Spring Security provides `DelegatingSecurityContextAsyncTaskExecutor` (and `DelegatingSecurityContextRunnable`), which copy the `SecurityContext` and clear it afterwards.

> [!WARNING] Copy values, not mutable request objects
> Copy small immutable values (IDs, a security context) rather than request-scoped objects such as the `HttpServletRequest`. The async task may run after the request has completed, when the servlet container has already recycled the request object.

## Duplicate Scheduling in a Cluster {#c6-scheduling-cluster-trap}

The **cluster scheduling trap** is the fact that `@Scheduled` is a *per-JVM* mechanism: each running instance of your application has its own scheduler and runs every scheduled method. Run three replicas behind a load balancer, and the nightly "send invoice reminders" job sends every reminder three times. Nothing in Spring's scheduling coordinates between instances; it does not know other instances exist.

```mermaid title="Three replicas, three runs"
flowchart LR
    T["02:00 trigger"] --> A["replica 1: sendReminders()"]
    T --> B["replica 2: sendReminders()"]
    T --> C["replica 3: sendReminders()"]
    A --> D[("customers table")]
    B --> D
    C --> D
```

The bug often appears only after scaling: the job was correct with one instance, and an autoscaler or a rolling deployment (where old and new pods briefly overlap) silently duplicates it. Depending on the job, the result is harmless (an idempotent cache refresh), wasteful (three identical reports), or damaging (duplicate emails, double charges, races on the same rows).

### Fixes, from simplest to most robust

**Make the job idempotent.** If running it twice changes nothing — "mark sessions older than 24 hours as expired" — duplicates cost only CPU. This is worth doing anyway, because even a single instance can run a job twice around a crash or restart.

**Use a distributed lock.** Each instance tries to take a lock before running the job; only the winner runs it. **ShedLock** is the common library for this in Spring: annotate the method with `@SchedulerLock(name = "sendReminders", lockAtMostFor = "PT10M", lockAtLeastFor = "PT1M")`, and it stores the lock in a database table, Redis or another shared store. `lockAtMostFor` releases the lock if the holder dies mid-run; `lockAtLeastFor` stops a second instance whose clock is slightly behind from re-running a fast job in the same slot. ShedLock is a lock with a lease, not a scheduler: if the lock holder is paused longer than `lockAtMostFor` (a long GC pause, a frozen VM), another instance can start while the first is still running ([[c10-lock-safety]]). Choose `lockAtMostFor` well above the job's longest run.

**Claim work row by row.** For jobs that process a queue of records, let every instance run and have each claim different rows with `SELECT ... FOR UPDATE SKIP LOCKED` ([[c7-nowait-skip-locked]]). This turns duplication into parallelism: three instances share the work instead of repeating it.

**Run the job in one place.** Move it to a dedicated single-replica deployment, a Kubernetes `CronJob`, or a scheduler service. This removes the coordination problem rather than solving it, at the cost of another deployable unit.

| Approach | Coordination | Good fit |
|---|---|---|
| Idempotent job | None needed | Recomputable state, refreshes |
| ShedLock / distributed lock | Shared lock with a lease | Classic "once per cluster" jobs |
| `SKIP LOCKED` claiming | Database row locks | Outbox and work-queue processing |
| Dedicated runner or `CronJob` | Infrastructure | Heavy batch jobs, separate scaling |

## In real systems

A typical Spring Boot service keeps `@Async` for best-effort side effects, with a named, bounded executor per kind of work and an MDC/tracing decorator so background logs can be joined to the request that caused them. Anything that must survive a restart goes through a durable mechanism: an outbox table polled by a `@Scheduled` job with `fixedDelay`, claiming rows with `SKIP LOCKED` so all replicas help. Nightly maintenance jobs use cron in UTC, guarded by ShedLock, with metrics on duration and failures so a job that silently fails every night is noticed. Long-running batch work moves to Spring Batch or a separate worker service once it outgrows a single method.

## Trade-offs and alternatives

`@Async` and `@Scheduled` are convenient because they need no infrastructure, and limited for the same reason: tasks are in memory, uncoordinated across instances, and invisible unless you add metrics. For durable background work, use a message broker (Kafka, RabbitMQ) or a database-backed job queue. For distributed or persistent schedules, use Quartz with a JDBC job store, a Kubernetes `CronJob`, or a cloud scheduler. `CompletableFuture.supplyAsync(..., executor)` with an injected executor is a reasonable alternative to `@Async` when you want the asynchrony visible in the code rather than hidden behind a proxy.

## Common mistakes

**Forgetting `@EnableAsync` or `@EnableScheduling`.** The annotations are silently ignored. Check thread names in logs: an "async" method logging from `http-nio-8080-exec-1` is running synchronously.

**Calling an `@Async` method from the same class.** Self-invocation bypasses the proxy. Move the method to another bean.

**Returning a plain value from `@Async`.** The caller receives `null`. Return `CompletableFuture<T>`.

**Swallowed exceptions in `void` async methods.** They only reach the log. Configure an `AsyncUncaughtExceptionHandler` or return a future and handle it.

**Trusting the default pool sizes.** The executor's unbounded queue never lets it grow; the scheduler's single thread serialises all jobs. Set both deliberately.

**Five-field cron expressions.** Spring needs six fields, seconds first.

**Ignoring the cluster.** Every replica runs every `@Scheduled` method. Make jobs idempotent and lock or claim work.

**Leaking thread-local context.** A decorator that sets context without clearing it in `finally` attaches stale request IDs or users to later tasks.

## Interview perspective

**"Why might an `@Async` method run synchronously?"** Missing `@EnableAsync`, self-invocation, a `private` or `final` method, or an object not managed by Spring. The strong answer explains the proxy mechanism behind all four.

**"fixedRate or fixedDelay for polling a table?"** `fixedDelay`, because it guarantees a pause after each run, so a slow run cannot cause back-to-back load. Mention that runs of one task never overlap either way.

**"What are Spring Boot's default executor settings and what is wrong with them for production?"** Core 8 with an unbounded queue, so it never grows and never rejects; latency and memory grow silently. A bounded queue, explicit max size and a rejection policy make overload visible.

**Follow-up: "Your service runs on four pods. How do you make a nightly job run once?"** Distributed lock (ShedLock) with sensible `lockAtMostFor`, idempotency as a second defence, or move the job to a single runner. Bonus: mention that locks with leases are not perfectly safe under long pauses.

## Practice

1. Write a `NotificationService` with an `@Async` method returning `CompletableFuture<Boolean>`, and a caller that sends three notifications in parallel and waits for all of them with `CompletableFuture.allOf`.
2. In `ProxyDemo`, make `generateAll` run `generate` asynchronously without changing the proxy, by restructuring the classes.
3. Change `RateDelayDemo` so the job takes 1500 ms with a 1000 ms period. Predict the start times for both triggers, then run it.
4. Configure the auto-configured executor so it never holds more than 200 waiting tasks, and describe what an `@Async` caller sees when the 201st task arrives.
5. Design the nightly invoice-reminder job for a service with three replicas. Say which of idempotency, locking and work claiming you would use and why.

```quiz
Q: A bean's `processAll()` method calls its own `@Async` method `processOne()` in a loop. `@EnableAsync` is present. What happens?
- [ ] Each `processOne()` call runs on a pool thread
- [x] Every `processOne()` call runs synchronously on the thread that called `processAll()`
- [ ] Spring throws an exception at startup about self-invocation
- [ ] Only the first call runs asynchronously
> `@Async` is applied by a proxy, and `processOne()` called inside the same object uses `this`, the raw target, so the proxy never sees it. Spring gives no warning. Moving `processOne()` to another bean makes each call cross the proxy.
```

```quiz
Q: A job annotated `@Scheduled(fixedRate = 1000)` takes 1500 ms each time on a single-thread scheduler. What is the pattern of runs?
- [ ] Two runs overlap, because a new one starts every second
- [ ] Every other trigger is skipped, so it runs every 2 seconds with gaps
- [x] Runs happen back to back: each starts as soon as the previous one ends
- [ ] The scheduler throws because the job is slower than its rate
> Executions of the same periodic task never overlap; an overdue run starts immediately after the current one finishes. So a job slower than its rate runs continuously with no pause, which is why `fixedDelay` is safer for work that loads a shared resource.
```

```quiz
Q: You set `spring.task.execution.pool.max-size=50` but leave the other defaults. Under heavy load, how many threads does the auto-configured executor use?
- [ ] 50, because max-size is the limit
- [x] 8, because the unbounded queue never fills, and extra threads are only created when the queue is full
- [ ] Unlimited, because the queue capacity is Integer.MAX_VALUE
- [ ] 1, because the executor starts with one thread
> A `ThreadPoolTaskExecutor` grows beyond its core size (8 by default) only when its queue rejects a task. The default queue capacity is `Integer.MAX_VALUE`, so tasks queue instead and max-size never takes effect. Set `queue-capacity` to make max-size meaningful.
```

## Quick revision {#quick-revision}

- `@EnableAsync` + `@Async`: proxy submits the call to a `TaskExecutor`. Return `void`, `CompletableFuture<T>` or `Future<T>`; other types give the caller `null`.
- `void` async exceptions go to `AsyncUncaughtExceptionHandler` (default: log). `@Async("name")` picks an executor.
- Self-invocation, `private`, `final`, `static` and `new`-created objects bypass the proxy: method runs synchronously. Fix: move to another bean.
- `@Async` runs outside the caller's transaction; in-memory tasks are lost on crash.
- `@EnableScheduling` + `@Scheduled`: no-arg, `void`. Exceptions are logged; schedule continues. `cron = "-"` disables.
- `fixedDelay`: end → next start. `fixedRate`: start → start; slow runs go back to back, never overlap. `initialDelay`, `timeUnit`, `...String` with `PT30S`.
- Spring cron: 6 fields, seconds first; `L`, `W`, `#`, `@daily` since 5.3; set `zone`, beware DST.
- Boot executor `applicationTaskExecutor`: core 8, unbounded queue (max-size ineffective), prefix `task-`; configure `spring.task.execution.pool.*` and `shutdown.*`.
- Boot scheduler `taskScheduler`: **1 thread**, prefix `scheduling-`; long jobs starve others. `spring.task.scheduling.pool.size`.
- Virtual threads (`spring.threads.virtual.enabled`, Boot 3.2+): `SimpleAsyncTaskExecutor` / `SimpleAsyncTaskScheduler`.
- `TaskDecorator`: capture on submitting thread, restore and clear in `finally` on worker. Boot applies a `TaskDecorator` bean to its executor. `ContextPropagatingTaskDecorator` (6.1) for MDC and tracing.
- Clusters: every replica runs every `@Scheduled` job. Idempotency, ShedLock (`lockAtMostFor`/`lockAtLeastFor`), `SKIP LOCKED`, or a single runner.

## Key takeaways {#key-takeaways}

- `@Async` and `@Scheduled` do nothing without their `@Enable...` annotations, and `@Async` only works for calls that cross a Spring proxy.
- Async tasks live in memory, outside the caller's transaction and thread-local context; use them for best-effort work and propagate context explicitly with a `TaskDecorator`.
- `fixedDelay` leaves a gap after every run, `fixedRate` keeps start times, and cron follows the calendar in a time zone you should choose deliberately.
- Boot's defaults are deliberately simple — an executor with an unbounded queue and a scheduler with one thread — so size both for production.
- Scheduling is per JVM: in a cluster, design every scheduled job to be idempotent and coordinated with a lock, row claiming or a single runner.
