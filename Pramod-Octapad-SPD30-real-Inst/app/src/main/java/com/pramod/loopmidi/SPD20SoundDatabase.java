package com.pramod.loopmidi;

import android.content.Context;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

final class SPD20SoundDatabase {
    private static final String[] ASSET_NAMES = {
            "spd20-instrument-series.zip",
            "spd20-pro-part1.zip",
            "spd20-pro-part2.zip",
            "spd20-pro-part3.zip"
    };
    private static final String DATABASE_VERSION = "10";
    private static final long MAX_EXTRACTED_BYTES = 500L * 1024L * 1024L;

    private SPD20SoundDatabase() {}

    static Map<String, List<File>> load(Context context) throws IOException {
        File root = new File(context.getFilesDir(), "spd20-instrument-database");
        File stagingRoot = new File(context.getFilesDir(), "spd20-instrument-database-staging");
        File backupRoot = new File(context.getFilesDir(), "spd20-instrument-database-previous");
        File marker = new File(root, ".complete");
        if (marker.isFile() && DATABASE_VERSION.equals(readMarker(marker))) {
            Map<String, List<File>> cached = scan(root);
            if (!cached.isEmpty()) return cached;
        }

        deleteRecursively(stagingRoot);
        if (!stagingRoot.mkdirs()) {
            throw new IOException("Could not create SPD-20 instrument database directory");
        }

        long extractedBytes = 0;
        int wavCount = 0;
        byte[] buffer = new byte[16384];
        for (String assetName : ASSET_NAMES) {
            try (InputStream asset = new BufferedInputStream(context.getAssets().open(assetName));
                 ZipInputStream zip = new ZipInputStream(asset)) {
                boolean proAsset = assetName.startsWith("spd20-pro-");
                ZipEntry entry;
                while ((entry = zip.getNextEntry()) != null) {
                    if (entry.isDirectory()) {
                        zip.closeEntry();
                        continue;
                    }
                    String[] parts = entry.getName().split("/");
                    if (parts.length != 3 || !parts[2].toLowerCase(Locale.US).endsWith(".wav")
                            || !isSafePathPart(parts[1]) || !isSafePathPart(parts[2])) {
                        zip.closeEntry();
                        continue;
                    }

                    String seriesName = proAsset ? "SPD20_PRO_" + parts[1] : parts[1];
                    File seriesDirectory = new File(stagingRoot, seriesName);
                    if (!seriesDirectory.isDirectory() && !seriesDirectory.mkdirs()) {
                        throw new IOException("Could not create SPD-20 series directory " + seriesName);
                    }
                    File output = new File(seriesDirectory, parts[2]);
                if (!output.getCanonicalPath().startsWith(
                        stagingRoot.getCanonicalPath() + File.separator)) {
                    throw new IOException("Invalid SPD-20 archive path");
                }
                try (BufferedOutputStream stream =
                             new BufferedOutputStream(new FileOutputStream(output))) {
                    int count;
                    while ((count = zip.read(buffer)) != -1) {
                        extractedBytes += count;
                        if (extractedBytes > MAX_EXTRACTED_BYTES) {
                            throw new IOException("SPD-20 instrument database is unexpectedly large");
                        }
                        stream.write(buffer, 0, count);
                    }
                }
                    wavCount++;
                    zip.closeEntry();
                }
            }
        }
        if (wavCount == 0) throw new IOException("No SPD-20 WAV files were found in the database");

        try (FileOutputStream stream = new FileOutputStream(new File(stagingRoot, ".complete"))) {
            stream.write(DATABASE_VERSION.getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }

        deleteRecursively(backupRoot);
        boolean hadPreviousDatabase = root.exists();
        if (hadPreviousDatabase && !root.renameTo(backupRoot)) {
            throw new IOException("Could not preserve the previous SPD-20 instrument database");
        }
        if (!stagingRoot.renameTo(root)) {
            if (hadPreviousDatabase && !backupRoot.renameTo(root)) {
                throw new IOException("Could not install or restore the SPD-20 instrument database");
            }
            throw new IOException("Could not install the new SPD-20 instrument database");
        }
        deleteRecursively(backupRoot);
        return scan(root);
    }

    private static void deleteRecursively(File file) throws IOException {
        if (!file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children == null) throw new IOException("Could not inspect " + file.getName());
            for (File child : children) deleteRecursively(child);
        }
        if (!file.delete()) throw new IOException("Could not remove " + file.getName());
    }

    private static String readMarker(File marker) throws IOException {
        byte[] bytes = new byte[(int) marker.length()];
        try (InputStream stream = new java.io.FileInputStream(marker)) {
            int offset = 0;
            while (offset < bytes.length) {
                int count = stream.read(bytes, offset, bytes.length - offset);
                if (count < 0) break;
                offset += count;
            }
            return new String(bytes, 0, offset, java.nio.charset.StandardCharsets.UTF_8);
        }
    }

    private static boolean isSafePathPart(String part) {
        if (part.isEmpty() || ".".equals(part) || "..".equals(part)) return false;
        for (int i = 0; i < part.length(); i++) {
            char character = part.charAt(i);
            if (!((character >= 'A' && character <= 'Z')
                    || (character >= 'a' && character <= 'z')
                    || (character >= '0' && character <= '9')
                    || " _().,!'-\"[]*".indexOf(character) >= 0)) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, List<File>> scan(File root) throws IOException {
        File[] directories = root.listFiles(File::isDirectory);
        if (directories == null) return Collections.emptyMap();
        List<File> seriesDirectories = new ArrayList<>();
        Collections.addAll(seriesDirectories, directories);
        seriesDirectories.sort(Comparator.comparing(File::getName, String.CASE_INSENSITIVE_ORDER));

        Map<String, List<File>> result = new LinkedHashMap<>();
        for (File directory : seriesDirectories) {
            File[] files = directory.listFiles(file -> file.isFile()
                    && file.getName().toLowerCase(Locale.US).endsWith(".wav"));
            if (files == null || files.length == 0) continue;
            List<File> sounds = new ArrayList<>();
            Collections.addAll(sounds, files);
            sounds.sort((left, right) -> {
                int leftSequence = leadingSequenceNumber(left.getName());
                int rightSequence = leadingSequenceNumber(right.getName());
                if (leftSequence >= 0 && rightSequence < 0) return -1;
                if (leftSequence < 0 && rightSequence >= 0) return 1;
                if (leftSequence >= 0 && leftSequence != rightSequence) {
                    return Integer.compare(leftSequence, rightSequence);
                }
                return compareNatural(left.getName(), right.getName());
            });
            result.put(directory.getName(), sounds);
        }
        return result;
    }

    private static int leadingSequenceNumber(String name) {
        int index = 0;
        while (index < name.length() && isAsciiLetter(name.charAt(index))) index++;
        boolean hasLetterPrefix = index > 0;
        int start = index;
        while (index < name.length() && Character.isDigit(name.charAt(index))) index++;
        if (start == index) return -1;
        if (hasLetterPrefix) {
            if (index < name.length() && name.charAt(index) != ' ' && name.charAt(index) != '-') {
                return -1;
            }
        } else if (index >= name.length() || name.charAt(index) != '-') {
            return -1;
        }
        int value = 0;
        for (int digitIndex = start; digitIndex < index; digitIndex++) {
            int digit = name.charAt(digitIndex) - '0';
            if (value > (Integer.MAX_VALUE - digit) / 10) return -1;
            value = value * 10 + digit;
        }
        return value;
    }

    private static boolean isAsciiLetter(char character) {
        return (character >= 'A' && character <= 'Z')
                || (character >= 'a' && character <= 'z');
    }

    private static int compareNatural(String left, String right) {
        int leftIndex = 0;
        int rightIndex = 0;
        while (leftIndex < left.length() && rightIndex < right.length()) {
            char leftChar = Character.toLowerCase(left.charAt(leftIndex));
            char rightChar = Character.toLowerCase(right.charAt(rightIndex));
            if (Character.isDigit(leftChar) && Character.isDigit(rightChar)) {
                int leftEnd = leftIndex;
                int rightEnd = rightIndex;
                while (leftEnd < left.length() && Character.isDigit(left.charAt(leftEnd))) leftEnd++;
                while (rightEnd < right.length() && Character.isDigit(right.charAt(rightEnd))) rightEnd++;
                String leftDigits = left.substring(leftIndex, leftEnd);
                String rightDigits = right.substring(rightIndex, rightEnd);
                int byLength = Integer.compare(leftDigits.length(), rightDigits.length());
                if (byLength != 0) return byLength;
                int byDigits = leftDigits.compareTo(rightDigits);
                if (byDigits != 0) return byDigits;
                leftIndex = leftEnd;
                rightIndex = rightEnd;
                continue;
            }
            if (leftChar != rightChar) return Character.compare(leftChar, rightChar);
            leftIndex++;
            rightIndex++;
        }
        return Integer.compare(left.length() - leftIndex, right.length() - rightIndex);
    }
}
