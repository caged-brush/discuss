package com.example.myapplication;

import androidx.arch.core.executor.ArchTaskExecutor;
import androidx.arch.core.executor.TaskExecutor;

import org.junit.rules.TestWatcher;
import org.junit.runner.Description;

/**
 * Makes LiveData work in plain JVM tests: values posted from "background threads" arrive
 * immediately on the calling thread. Same idea as androidx.arch.core's InstantTaskExecutorRule,
 * without pulling in that artifact and its mocking library.
 */
public final class InstantLiveDataRule extends TestWatcher {
    @Override
    protected void starting(Description description) {
        ArchTaskExecutor.getInstance().setDelegate(new TaskExecutor() {
            @Override
            public void executeOnDiskIO(Runnable runnable) {
                runnable.run();
            }

            @Override
            public void postToMainThread(Runnable runnable) {
                runnable.run();
            }

            @Override
            public boolean isMainThread() {
                return true;
            }
        });
    }

    @Override
    protected void finished(Description description) {
        ArchTaskExecutor.getInstance().setDelegate(null);
    }
}
