package com.tuluwario.cropleaf.ml;

import android.content.ContentResolver;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Matrix;
import android.net.Uri;

import androidx.exifinterface.media.ExifInterface;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

/** Photo decoding and the exact preprocessing the model was trained with. */
public final class ImagePrep {
    public static final int MAX_SIDE = 1280;

    /** Decodes a photo of any size without loading it at full resolution, upright. */
    public static Bitmap decode(Context c, Uri uri, int maxSide) throws IOException {
        ContentResolver r = c.getContentResolver();
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream in = r.openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw new IOException("not an image");

        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        o.inSampleSize = 1;
        int longest = Math.max(bounds.outWidth, bounds.outHeight);
        while (longest / (o.inSampleSize * 2) >= maxSide) o.inSampleSize *= 2;
        Bitmap b;
        try (InputStream in = r.openInputStream(uri)) {
            b = BitmapFactory.decodeStream(in, null, o);
        }
        if (b == null) throw new IOException("not an image");

        int rotation = 0;
        try (InputStream in = r.openInputStream(uri)) {
            if (in != null) rotation = new ExifInterface(in).getRotationDegrees();
        } catch (IOException ignored) {
            // No EXIF data: keep the photo as it is.
        }
        float scale = Math.min(1f, (float) maxSide / Math.max(b.getWidth(), b.getHeight()));
        Matrix m = new Matrix();
        m.postScale(scale, scale);
        m.postRotate(rotation);
        Bitmap out = Bitmap.createBitmap(b, 0, 0, b.getWidth(), b.getHeight(), m, true);
        return flatten(out);
    }

    /** Puts transparent pictures on white so they look the same everywhere. */
    private static Bitmap flatten(Bitmap b) {
        if (!b.hasAlpha()) return b;
        Bitmap out = Bitmap.createBitmap(b.getWidth(), b.getHeight(), Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(Color.WHITE);
        canvas.drawBitmap(b, 0, 0, null);
        return out;
    }

    /** Saving through a Bitmap also drops EXIF data such as GPS location. */
    public static void saveJpeg(Bitmap b, File file) throws IOException {
        try (OutputStream out = new FileOutputStream(file)) {
            if (!b.compress(Bitmap.CompressFormat.JPEG, 92, out)) throw new IOException("could not save photo");
        }
    }

    /** Halves the picture until it is close to the target, then resizes: avoids aliasing. */
    public static Bitmap resize(Bitmap src, int width, int height) {
        Bitmap b = src;
        while (b.getWidth() >= width * 2 && b.getHeight() >= height * 2) {
            b = Bitmap.createScaledBitmap(b, b.getWidth() / 2, b.getHeight() / 2, true);
        }
        return Bitmap.createScaledBitmap(b, width, height, true);
    }

    /** Pads to a square with grey so the leaf keeps its shape when resized. */
    public static Bitmap padSquare(Bitmap b) {
        int side = Math.max(b.getWidth(), b.getHeight());
        if (b.getWidth() == b.getHeight()) return b;
        Bitmap out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(out);
        canvas.drawColor(Color.rgb(128, 128, 128));
        canvas.drawBitmap(b, (side - b.getWidth()) / 2, (side - b.getHeight()) / 2, null);
        return out;
    }

    /** Padded to a square, resized, then RGB in the order and range MobileNetV2 expects. */
    public static FloatBuffer toInput(Bitmap photo, int size) {
        Bitmap b = resize(padSquare(photo), size, size);
        int[] px = new int[size * size];
        b.getPixels(px, 0, size, 0, 0, size, size);
        float[] mean = {0.485f, 0.456f, 0.406f};
        float[] std = {0.229f, 0.224f, 0.225f};
        FloatBuffer buf = ByteBuffer.allocateDirect(size * size * 3 * 4).order(ByteOrder.nativeOrder()).asFloatBuffer();
        for (int channel = 0; channel < 3; channel++) {
            int shift = 16 - 8 * channel;
            for (int p : px) buf.put((((p >> shift) & 0xFF) / 255f - mean[channel]) / std[channel]);
        }
        buf.rewind();
        return buf;
    }
}
