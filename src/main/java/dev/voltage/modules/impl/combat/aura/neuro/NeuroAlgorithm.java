package dev.voltage.modules.impl.combat.aura.neuro;

import dev.voltage.Voltage;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class NeuroAlgorithm {
   public static final NeuroAlgorithm INSTANCE = new NeuroAlgorithm();

   private static final int VERSION = 2;
   private static final int FEATURE_COUNT = NeuroData.FEATURE_COUNT;
   private static final int DESIGN_COUNT = FEATURE_COUNT + 1;
   private static final int MAX_CLUSTERS = 160;
   private static final int MAX_ITERATIONS = 18;
   private static final int MAX_TRAIN_SAMPLES = 30000;
   private static final int TOP_CLUSTERS = 4;
   private static final double MIN_SIGMA = 0.08;
   private static final double MAX_FEATURE = 8.0;
   private static final double RIDGE = 1.0E-2;

   private volatile Model model;
   private volatile long loadedStamp = -1L;
   private volatile boolean failed;

   private NeuroAlgorithm() {
   }

   public boolean isReady() {
      this.ensureLoaded();
      return this.model != null;
   }

   public synchronized void invalidate() {
      this.model = null;
      this.loadedStamp = -1L;
      this.failed = false;
   }

   public Prediction predict(float[] features) {
      this.ensureLoaded();
      Model current = this.model;
      if (current == null || features == null || features.length != FEATURE_COUNT) {
         return null;
      }

      double[] normalized = new double[FEATURE_COUNT];
      for (int i = 0; i < FEATURE_COUNT; i++) {
         if (!Float.isFinite(features[i])) {
            return null;
         }

         double mean = Double.isFinite(current.mean[i]) ? current.mean[i] : 0.0;
         double std = Double.isFinite(current.std[i]) && Math.abs(current.std[i]) > 1.0E-6 ? current.std[i] : 1.0;
         normalized[i] = clamp((features[i] - mean) / std, -MAX_FEATURE, MAX_FEATURE);
      }

      return predict(current, normalized);
   }

   private static Prediction predict(Model model, double[] normalized) {
      double sigmaSquared = Math.max(MIN_SIGMA * MIN_SIGMA, model.sigma * model.sigma);
      double denominator = 2.0 * sigmaSquared;
      int top = Math.min(TOP_CLUSTERS, model.centers.length);
      int[] indices = new int[top];
      double[] distances = new double[top];
      for (int i = 0; i < top; i++) {
         indices[i] = -1;
         distances[i] = Double.MAX_VALUE;
      }

      for (int c = 0; c < model.centers.length; c++) {
         double distance = squaredDistance(normalized, model.centers[c]);
         if (distance >= distances[top - 1]) {
            continue;
         }

         int position = top - 1;
         while (position > 0 && distance < distances[position - 1]) {
            distances[position] = distances[position - 1];
            indices[position] = indices[position - 1];
            position--;
         }

         distances[position] = distance;
         indices[position] = c;
      }

      double[] weights = new double[top];
      double weightSum = 0.0;
      for (int i = 0; i < top; i++) {
         if (indices[i] < 0) {
            continue;
         }

         weights[i] = Math.exp(-distances[i] / denominator);
         weightSum += weights[i];
      }

      if (weightSum < 1.0E-9) {
         return evaluate(model.fallback, normalized, 0.0F);
      }

      double yaw = 0.0;
      double pitch = 0.0;
      for (int i = 0; i < top; i++) {
         if (indices[i] < 0 || weights[i] <= 0.0) {
            continue;
         }

         double[] yawWeights = model.weights[indices[i]][0];
         double[] pitchWeights = model.weights[indices[i]][1];
         yaw += weights[i] * dot(yawWeights, normalized);
         pitch += weights[i] * dot(pitchWeights, normalized);
      }

      float confidence = (float)Math.exp(-distances[0] / denominator);
      return new Prediction((float)(yaw / weightSum), (float)(pitch / weightSum), confidence);
   }

   private static Prediction evaluate(double[][] weights, double[] normalized, float confidence) {
      return new Prediction((float)dot(weights[0], normalized), (float)dot(weights[1], normalized), confidence);
   }

   private static double dot(double[] weights, double[] normalized) {
      double sum = weights[0];
      for (int i = 0; i < FEATURE_COUNT; i++) {
         sum += weights[i + 1] * normalized[i];
      }

      return sum;
   }

   public TrainResult train(File samplesFile, File modelFile) throws IOException {
      long started = System.currentTimeMillis();
      List<double[]> rows = readSamples(samplesFile);
      if (rows.size() < 16) {
         throw new IOException("Мало сэмплов: " + rows.size());
      }

      Collections.shuffle(rows, new Random(42L));
      if (rows.size() > MAX_TRAIN_SAMPLES) {
         rows = new ArrayList<>(rows.subList(0, MAX_TRAIN_SAMPLES));
      }

      List<double[]> trainRows = new ArrayList<>(rows.size());
      List<double[]> validationRows = new ArrayList<>();
      for (int i = 0; i < rows.size(); i++) {
         if (i % 8 == 0) {
            validationRows.add(rows.get(i));
         } else {
            trainRows.add(rows.get(i));
         }
      }

      if (trainRows.size() < 8) {
         trainRows = rows;
         validationRows = Collections.emptyList();
      }

      double[] mean = new double[FEATURE_COUNT];
      double[] std = new double[FEATURE_COUNT];
      computeNormalization(trainRows, mean, std);
      double[][] x = new double[trainRows.size()][FEATURE_COUNT];
      double[][] y = new double[trainRows.size()][2];
      for (int r = 0; r < trainRows.size(); r++) {
         double[] row = trainRows.get(r);
         for (int i = 0; i < FEATURE_COUNT; i++) {
            x[r][i] = clamp((row[i] - mean[i]) / std[i], -MAX_FEATURE, MAX_FEATURE);
         }

         y[r][0] = row[FEATURE_COUNT];
         y[r][1] = row[FEATURE_COUNT + 1];
      }

      int clusterCount = Math.min(MAX_CLUSTERS, Math.max(2, trainRows.size() / 8));
      double[][] centers = initializeCenters(x, clusterCount);
      int[] assignments = new int[x.length];
      for (int iteration = 0; iteration < MAX_ITERATIONS; iteration++) {
         double shift = assignAndUpdate(x, centers, assignments);
         if (shift < 1.0E-4) {
            break;
         }
      }

      double[][] fallback = fitGlobal(x, y);
      double[][][] weights = fitClusters(x, y, assignments, clusterCount, fallback);
      double sigma = computeSigma(x, centers);
      Model trained = new Model(mean, std, centers, weights, fallback, sigma);
      double yawMae = 0.0;
      double pitchMae = 0.0;
      if (!validationRows.isEmpty()) {
         double yawError = 0.0;
         double pitchError = 0.0;
         int counted = 0;
         for (double[] row : validationRows) {
            double[] normalized = new double[FEATURE_COUNT];
            for (int i = 0; i < FEATURE_COUNT; i++) {
               normalized[i] = clamp((row[i] - mean[i]) / std[i], -MAX_FEATURE, MAX_FEATURE);
            }

            Prediction prediction = predict(trained, normalized);
            if (prediction != null) {
               yawError += Math.abs(prediction.dYaw() - row[FEATURE_COUNT]);
               pitchError += Math.abs(prediction.dPitch() - row[FEATURE_COUNT + 1]);
               counted++;
            }
         }

         if (counted > 0) {
            yawMae = yawError / counted;
            pitchMae = pitchError / counted;
         }
      }

      saveModel(modelFile, trained);
      this.model = trained;
      this.loadedStamp = modelFile.lastModified();
      this.failed = false;
      return new TrainResult(
         trainRows.size(),
         validationRows.size(),
         clusterCount,
         yawMae,
         pitchMae,
         System.currentTimeMillis() - started
      );
   }

   private static List<double[]> readSamples(File file) throws IOException {
      List<double[]> rows = new ArrayList<>();
      try (BufferedReader reader = new BufferedReader(new FileReader(file))) {
         String line;
         boolean header = true;
         while ((line = reader.readLine()) != null) {
            if (header) {
               header = false;
               if (!line.isEmpty() && Character.isLetter(line.charAt(0))) {
                  continue;
               }
            }

            String[] parts = line.split(",");
            if (parts.length < FEATURE_COUNT + 2) {
               continue;
            }

            double[] row = new double[FEATURE_COUNT + 2];
            boolean valid = true;
            for (int i = 0; i < row.length; i++) {
               try {
                  row[i] = Double.parseDouble(parts[i].trim());
               } catch (NumberFormatException e) {
                  valid = false;
                  break;
               }

               if (!Double.isFinite(row[i]) || Math.abs(row[i]) > 1.0E4) {
                  valid = false;
                  break;
               }
            }

            if (!valid) {
               continue;
            }

            if (Math.abs(row[FEATURE_COUNT]) > 90.0 || Math.abs(row[FEATURE_COUNT + 1]) > 60.0) {
               continue;
            }

            rows.add(row);
         }
      }

      return rows;
   }

   private static void computeNormalization(List<double[]> rows, double[] mean, double[] std) {
      for (double[] row : rows) {
         for (int i = 0; i < FEATURE_COUNT; i++) {
            mean[i] += row[i];
         }
      }

      for (int i = 0; i < FEATURE_COUNT; i++) {
         mean[i] /= rows.size();
      }

      for (double[] row : rows) {
         for (int i = 0; i < FEATURE_COUNT; i++) {
            double diff = row[i] - mean[i];
            std[i] += diff * diff;
         }
      }

      for (int i = 0; i < FEATURE_COUNT; i++) {
         std[i] = Math.sqrt(std[i] / rows.size());
         if (std[i] < 1.0E-4) {
            std[i] = 1.0;
         }
      }
   }

   private static double[][] initializeCenters(double[][] samples, int clusterCount) {
      Random random = new Random(1337L);
      double[][] centers = new double[clusterCount][FEATURE_COUNT];
      int first = random.nextInt(samples.length);
      System.arraycopy(samples[first], 0, centers[0], 0, FEATURE_COUNT);
      double[] distances = new double[samples.length];
      for (int c = 1; c < clusterCount; c++) {
         double total = 0.0;
         for (int s = 0; s < samples.length; s++) {
            double best = Double.MAX_VALUE;
            for (int k = 0; k < c; k++) {
               best = Math.min(best, squaredDistance(samples[s], centers[k]));
            }

            distances[s] = best;
            total += best;
         }

         double target = random.nextDouble() * total;
         int chosen = samples.length - 1;
         for (int s = 0; s < samples.length; s++) {
            target -= distances[s];
            if (target <= 0.0) {
               chosen = s;
               break;
            }
         }

         System.arraycopy(samples[chosen], 0, centers[c], 0, FEATURE_COUNT);
      }

      return centers;
   }

   private static double assignAndUpdate(double[][] samples, double[][] centers, int[] assignments) {
      double[][] sums = new double[centers.length][FEATURE_COUNT];
      int[] counts = new int[centers.length];
      for (int s = 0; s < samples.length; s++) {
         int best = 0;
         double bestDistance = Double.MAX_VALUE;
         for (int c = 0; c < centers.length; c++) {
            double distance = squaredDistance(samples[s], centers[c]);
            if (distance < bestDistance) {
               bestDistance = distance;
               best = c;
            }
         }

         assignments[s] = best;
         counts[best]++;
         for (int i = 0; i < FEATURE_COUNT; i++) {
            sums[best][i] += samples[s][i];
         }
      }

      double shift = 0.0;
      for (int c = 0; c < centers.length; c++) {
         if (counts[c] == 0) {
            int replacement = (c * 31 + 7) % samples.length;
            System.arraycopy(samples[replacement], 0, centers[c], 0, FEATURE_COUNT);
            continue;
         }

         for (int i = 0; i < FEATURE_COUNT; i++) {
            double updated = sums[c][i] / counts[c];
            double diff = updated - centers[c][i];
            shift = Math.max(shift, Math.abs(diff));
            centers[c][i] = updated;
         }
      }

      return shift;
   }

   private static double[][] fitGlobal(double[][] x, double[][] y) {
      double[][] matrix = new double[DESIGN_COUNT][DESIGN_COUNT];
      double[][] rhs = new double[2][DESIGN_COUNT];
      double[] design = new double[DESIGN_COUNT];
      design[0] = 1.0;
      for (int s = 0; s < x.length; s++) {
         System.arraycopy(x[s], 0, design, 1, FEATURE_COUNT);
         addOuter(matrix, design);
         addScaled(rhs[0], design, y[s][0]);
         addScaled(rhs[1], design, y[s][1]);
      }

      addRidge(matrix);
      double[] yaw = solve(matrix, rhs[0]);
      double[] pitch = solve(matrix, rhs[1]);
      if (yaw == null || pitch == null) {
         return meanWeights(y);
      }

      return new double[][]{yaw, pitch};
   }

   private static double[][][] fitClusters(
      double[][] x, double[][] y, int[] assignments, int clusterCount, double[][] fallback
   ) {
      double[][][] matrices = new double[clusterCount][DESIGN_COUNT][DESIGN_COUNT];
      double[][][] rhs = new double[clusterCount][2][DESIGN_COUNT];
      int[] counts = new int[clusterCount];
      double[] design = new double[DESIGN_COUNT];
      design[0] = 1.0;
      for (int s = 0; s < x.length; s++) {
         int cluster = assignments[s];
         counts[cluster]++;
         System.arraycopy(x[s], 0, design, 1, FEATURE_COUNT);
         addOuter(matrices[cluster], design);
         addScaled(rhs[cluster][0], design, y[s][0]);
         addScaled(rhs[cluster][1], design, y[s][1]);
      }

      double[][][] weights = new double[clusterCount][2][DESIGN_COUNT];
      for (int c = 0; c < clusterCount; c++) {
         if (counts[c] < DESIGN_COUNT + 1) {
            weights[c][0] = fallback[0].clone();
            weights[c][1] = fallback[1].clone();
            continue;
         }

         addRidge(matrices[c]);
         double[] yaw = solve(matrices[c], rhs[c][0]);
         double[] pitch = solve(matrices[c], rhs[c][1]);
         if (yaw == null || pitch == null) {
            weights[c][0] = fallback[0].clone();
            weights[c][1] = fallback[1].clone();
         } else {
            weights[c][0] = yaw;
            weights[c][1] = pitch;
         }
      }

      return weights;
   }

   private static double[][] meanWeights(double[][] y) {
      double yaw = 0.0;
      double pitch = 0.0;
      for (double[] row : y) {
         yaw += row[0];
         pitch += row[1];
      }

      yaw /= y.length;
      pitch /= y.length;
      double[] yawWeights = new double[DESIGN_COUNT];
      double[] pitchWeights = new double[DESIGN_COUNT];
      yawWeights[0] = yaw;
      pitchWeights[0] = pitch;
      return new double[][]{yawWeights, pitchWeights};
   }

   private static void addOuter(double[][] matrix, double[] design) {
      for (int i = 0; i < DESIGN_COUNT; i++) {
         for (int j = 0; j < DESIGN_COUNT; j++) {
            matrix[i][j] += design[i] * design[j];
         }
      }
   }

   private static void addScaled(double[] target, double[] design, double value) {
      for (int i = 0; i < DESIGN_COUNT; i++) {
         target[i] += design[i] * value;
      }
   }

   private static void addRidge(double[][] matrix) {
      for (int i = 1; i < DESIGN_COUNT; i++) {
         matrix[i][i] += RIDGE;
      }
   }

   private static double[] solve(double[][] matrix, double[] rhs) {
      int size = rhs.length;
      double[][] augmented = new double[size][size + 1];
      for (int i = 0; i < size; i++) {
         System.arraycopy(matrix[i], 0, augmented[i], 0, size);
         augmented[i][size] = rhs[i];
      }

      for (int column = 0; column < size; column++) {
         int pivot = column;
         double best = Math.abs(augmented[column][column]);
         for (int row = column + 1; row < size; row++) {
            double value = Math.abs(augmented[row][column]);
            if (value > best) {
               best = value;
               pivot = row;
            }
         }

         if (best < 1.0E-12) {
            return null;
         }

         if (pivot != column) {
            double[] swap = augmented[pivot];
            augmented[pivot] = augmented[column];
            augmented[column] = swap;
         }

         double divisor = augmented[column][column];
         for (int row = column + 1; row < size; row++) {
            double factor = augmented[row][column] / divisor;
            if (factor == 0.0) {
               continue;
            }

            for (int j = column; j <= size; j++) {
               augmented[row][j] -= factor * augmented[column][j];
            }
         }
      }

      double[] result = new double[size];
      for (int row = size - 1; row >= 0; row--) {
         double sum = augmented[row][size];
         for (int column = row + 1; column < size; column++) {
            sum -= augmented[row][column] * result[column];
         }

         result[row] = sum / augmented[row][row];
         if (!Double.isFinite(result[row])) {
            return null;
         }
      }

      return result;
   }

   private static double computeSigma(double[][] samples, double[][] centers) {
      double total = 0.0;
      for (double[] sample : samples) {
         double best = Double.MAX_VALUE;
         for (double[] center : centers) {
            best = Math.min(best, squaredDistance(sample, center));
         }

         total += Math.sqrt(best);
      }

      double average = total / samples.length;
      return Math.max(MIN_SIGMA, average * 0.85);
   }

   private static double squaredDistance(double[] a, double[] b) {
      double sum = 0.0;
      for (int i = 0; i < FEATURE_COUNT; i++) {
         double diff = a[i] - b[i];
         sum += diff * diff;
      }

      return sum;
   }

   private static double clamp(double value, double min, double max) {
      return value < min ? min : (value > max ? max : value);
   }

   private synchronized void ensureLoaded() {
      File file;
      try {
         file = NeuroData.modelFile();
      } catch (Throwable t) {
         return;
      }

      if (!file.isFile()) {
         this.model = null;
         this.loadedStamp = -1L;
         this.failed = false;
         return;
      }

      long stamp = file.lastModified();
      if (this.model != null && stamp == this.loadedStamp) {
         return;
      }

      if (this.failed && stamp == this.loadedStamp) {
         return;
      }

      try {
         this.model = loadModel(file);
         this.loadedStamp = stamp;
         this.failed = false;
         Voltage.LOGGER.info("Neuro: алгоритм загружен ({} байт)", file.length());
      } catch (Throwable t) {
         this.model = null;
         this.loadedStamp = stamp;
         this.failed = true;
         Voltage.LOGGER.error("Neuro: не удалось загрузить алгоритм", t);
      }
   }

   private static void saveModel(File file, Model model) throws IOException {
      File parent = file.getParentFile();
      if (parent != null) {
         Files.createDirectories(parent.toPath());
      }

      try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new FileOutputStream(file)))) {
         out.writeInt(VERSION);
         out.writeInt(FEATURE_COUNT);
         out.writeInt(model.centers.length);
         for (int i = 0; i < FEATURE_COUNT; i++) {
            out.writeDouble(model.mean[i]);
            out.writeDouble(model.std[i]);
         }

         for (double[] center : model.centers) {
            for (double value : center) {
               out.writeDouble(value);
            }
         }

         for (double[][] cluster : model.weights) {
            for (double[] output : cluster) {
               for (double value : output) {
                  out.writeDouble(value);
               }
            }
         }

         for (double[] output : model.fallback) {
            for (double value : output) {
               out.writeDouble(value);
            }
         }

         out.writeDouble(model.sigma);
      }
   }

   private static Model loadModel(File file) throws IOException {
      try (DataInputStream in = new DataInputStream(new BufferedInputStream(new FileInputStream(file)))) {
         int version = in.readInt();
         int featureCount = in.readInt();
         int clusterCount = in.readInt();
         if (version != VERSION || featureCount != FEATURE_COUNT || clusterCount <= 0 || clusterCount > 4096) {
            throw new IOException("Неподдерживаемый формат модели");
         }

         double[] mean = new double[FEATURE_COUNT];
         double[] std = new double[FEATURE_COUNT];
         for (int i = 0; i < FEATURE_COUNT; i++) {
            mean[i] = in.readDouble();
            std[i] = in.readDouble();
         }

         double[][] centers = new double[clusterCount][FEATURE_COUNT];
         for (int c = 0; c < clusterCount; c++) {
            for (int i = 0; i < FEATURE_COUNT; i++) {
               centers[c][i] = in.readDouble();
            }
         }

         double[][][] weights = new double[clusterCount][2][DESIGN_COUNT];
         for (int c = 0; c < clusterCount; c++) {
            for (int output = 0; output < 2; output++) {
               for (int i = 0; i < DESIGN_COUNT; i++) {
                  weights[c][output][i] = in.readDouble();
               }
            }
         }

         double[][] fallback = new double[2][DESIGN_COUNT];
         for (int output = 0; output < 2; output++) {
            for (int i = 0; i < DESIGN_COUNT; i++) {
               fallback[output][i] = in.readDouble();
            }
         }

         double sigma = in.readDouble();
         return new Model(mean, std, centers, weights, fallback, Math.max(MIN_SIGMA, sigma));
      }
   }

   public record Prediction(float dYaw, float dPitch, float confidence) {
   }

   public record TrainResult(
      int samples,
      int validationSamples,
      int clusters,
      double yawMae,
      double pitchMae,
      long millis
   ) {
   }

   private record Model(
      double[] mean,
      double[] std,
      double[][] centers,
      double[][][] weights,
      double[][] fallback,
      double sigma
   ) {
   }
}
