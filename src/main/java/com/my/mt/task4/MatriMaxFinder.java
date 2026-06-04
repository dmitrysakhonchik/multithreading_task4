package com.my.mt.task4;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

public final class MatriMaxFinder {

    private static final String DEFAULT_INPUT_FILE = "data.txt";
    private static final int COMPARISON_DELAY_MILLIS = 1;

    private MatriMaxFinder() {
    }

    public static void main(String[] args) {
        try {
            run();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            System.err.println("Program was interrupted.");
        } catch (IOException | IllegalArgumentException | ExecutionException e) {
            System.err.println("Error: " + e.getMessage());
        }
    }

    private static void run() throws IOException, InterruptedException, ExecutionException {
        Path inputPath = Path.of(DEFAULT_INPUT_FILE);
        int[][] matrix = readMatrix(inputPath);
        int workersCount = Math.min(matrix.length, Runtime.getRuntime().availableProcessors());

        long sequentialStartedAt = System.nanoTime();
        int sequentialMax = findMaxSequentially(matrix);
        long sequentialElapsedMillis = elapsedMillisSince(sequentialStartedAt);

        long concurrentStartedAt = System.nanoTime();
        int concurrentMax = findMaxConcurrently(matrix, workersCount);
        long concurrentElapsedMillis = elapsedMillisSince(concurrentStartedAt);

        System.out.printf("Sequential max: %d, time: %d ms%n",
                sequentialMax, sequentialElapsedMillis);
        System.out.printf("Concurrent max: %d, time: %d ms%n",
                concurrentMax, concurrentElapsedMillis);
    }

    private static long elapsedMillisSince(long startedAt) {
        return TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - startedAt);
    }

    private static int findMaxSequentially(int[][] matrix) throws InterruptedException {
        int max = matrix[0][0];

        for (int rowIndex = 0; rowIndex < matrix.length; rowIndex++) {
            int[] row = matrix[rowIndex];
            int columnStartIndex = rowIndex == 0 ? 1 : 0;

            for (int columnIndex = columnStartIndex; columnIndex < row.length; columnIndex++) {
                max = maxWithDelay(max, row[columnIndex]);
            }
        }

        return max;
    }

    private static int findMaxConcurrently(int[][] matrix, int workersCount)
            throws InterruptedException, ExecutionException {
        ExecutorService executorService = Executors.newFixedThreadPool(workersCount);
        CountDownLatch rowsProcessedLatch = new CountDownLatch(matrix.length);
        List<Future<Integer>> rowMaxFutures = new ArrayList<>(matrix.length);

        try {
            for (int[] row : matrix) {
                Future<Integer> future = executorService.submit(() -> {
                    try {
                        return findMaxInRow(row);
                    } finally {
                        rowsProcessedLatch.countDown();
                    }
                });
                rowMaxFutures.add(future);
            }

            rowsProcessedLatch.await();
            return findMaxAmongRows(rowMaxFutures);
        } finally {
            executorService.shutdownNow();
        }
    }

    private static int findMaxInRow(int[] row) throws InterruptedException {
        int max = row[0];

        for (int columnIndex = 1; columnIndex < row.length; columnIndex++) {
            max = maxWithDelay(max, row[columnIndex]);
        }

        return max;
    }

    private static int findMaxAmongRows(List<Future<Integer>> rowMaxFutures)
            throws InterruptedException, ExecutionException {
        int max = rowMaxFutures.get(0).get();

        for (int futureIndex = 1; futureIndex < rowMaxFutures.size(); futureIndex++) {
            max = maxWithDelay(max, rowMaxFutures.get(futureIndex).get());
        }

        return max;
    }

    private static int maxWithDelay(int currentMax, int candidate) throws InterruptedException {
        TimeUnit.MILLISECONDS.sleep(COMPARISON_DELAY_MILLIS);
        return Math.max(candidate, currentMax);
    }

    private static int[][] readMatrix(Path path) throws IOException {
        List<int[]> rows = new ArrayList<>();
        int expectedColumnsCount = -1;

        try (BufferedReader reader = Files.newBufferedReader(path)) {
            String line;
            int lineNumber = 0;

            while ((line = reader.readLine()) != null) {
                lineNumber++;
                String trimmedLine = line.trim();

                if (trimmedLine.isEmpty()) {
                    continue;
                }

                String[] values = trimmedLine.split("\\s+");
                expectedColumnsCount = validateColumnsCount(
                        expectedColumnsCount,
                        values.length,
                        lineNumber
                );
                rows.add(parseRow(values, lineNumber));
            }
        }

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("Input file does not contain matrix rows.");
        }

        return rows.toArray(new int[0][]);
    }

    private static int validateColumnsCount(
            int expectedColumnsCount,
            int actualColumnsCount,
            int lineNumber
    ) {
        if (expectedColumnsCount == -1) {
            return actualColumnsCount;
        }

        if (actualColumnsCount != expectedColumnsCount) {
            throw new IllegalArgumentException(
                    "Matrix must be rectangular. Line " + lineNumber
                            + " contains " + actualColumnsCount
                            + " values instead of " + expectedColumnsCount + "."
            );
        }

        return expectedColumnsCount;
    }

    private static int[] parseRow(String[] values, int lineNumber) {
        int[] row = new int[values.length];

        for (int index = 0; index < values.length; index++) {
            try {
                row[index] = Integer.parseInt(values[index]);
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Line " + lineNumber + " contains invalid integer: " + values[index],
                        e
                );
            }
        }

        return row;
    }
}
