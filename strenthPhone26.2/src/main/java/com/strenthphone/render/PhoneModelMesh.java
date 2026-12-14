package com.strenthphone.render;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public final class PhoneModelMesh {
    public record Vertex(float x, float y, float z, float nx, float ny, float nz, float u, float v) {}

    public record Triangle(Vertex a, Vertex b, Vertex c, String part, String material) {}

    public static final float BODY_HEIGHT = 0.4560f;
    public static final float BODY_CENTER_Y = 0.2280f;
    public static final float SCREEN_MIN_X = -0.1286f;
    public static final float SCREEN_MAX_X = 0.1286f;
    public static final float SCREEN_MIN_Y = 0.0077f;
    public static final float SCREEN_MAX_Y = 0.4483f;
    public static final float SCREEN_Z = 0.0089f;

    private final List<Triangle> triangles;

    private PhoneModelMesh(List<Triangle> triangles) {
        this.triangles = triangles;
    }

    public List<Triangle> triangles() {
        return triangles;
    }

    public static PhoneModelMesh loadFromResource(String resourcePath) {
        try (InputStream stream = PhoneModelMesh.class.getResourceAsStream(resourcePath)) {
            if (stream == null) {
                return new PhoneModelMesh(List.of());
            }
            return parse(stream);
        } catch (IOException e) {
            return new PhoneModelMesh(List.of());
        }
    }

    private static PhoneModelMesh parse(InputStream stream) throws IOException {
        List<float[]> positions = new ArrayList<>();
        List<float[]> normals = new ArrayList<>();
        List<float[]> uvs = new ArrayList<>();
        List<Triangle> tris = new ArrayList<>();

        String currentPart = "phone_case";
        String currentMaterial = "Mat_Case";

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
            String line;
            while ((line = reader.readLine()) != null) {
                String trimmed = line.trim();
                if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                    continue;
                }
                if (trimmed.startsWith("o ")) {
                    currentPart = trimmed.substring(2).trim();
                } else if (trimmed.startsWith("usemtl ")) {
                    currentMaterial = trimmed.substring(7).trim();
                } else if (trimmed.startsWith("v ")) {
                    String[] p = trimmed.split("\\s+");
                    if (p.length >= 4) {
                        positions.add(new float[] {
                                Float.parseFloat(p[1]),
                                Float.parseFloat(p[2]),
                                Float.parseFloat(p[3])
                        });
                    }
                } else if (trimmed.startsWith("vn ")) {
                    String[] p = trimmed.split("\\s+");
                    if (p.length >= 4) {
                        normals.add(new float[] {
                                Float.parseFloat(p[1]),
                                Float.parseFloat(p[2]),
                                Float.parseFloat(p[3])
                        });
                    }
                } else if (trimmed.startsWith("vt ")) {
                    String[] p = trimmed.split("\\s+");
                    if (p.length >= 3) {
                        uvs.add(new float[] {
                                Float.parseFloat(p[1]),
                                Float.parseFloat(p[2])
                        });
                    }
                } else if (trimmed.startsWith("f ")) {
                    String[] p = trimmed.split("\\s+");
                    if (p.length >= 4) {
                        Vertex v0 = parseVertex(p[1], positions, normals, uvs);
                        for (int i = 2; i + 1 < p.length; i++) {
                            Vertex v1 = parseVertex(p[i], positions, normals, uvs);
                            Vertex v2 = parseVertex(p[i + 1], positions, normals, uvs);
                            tris.add(new Triangle(v0, v1, v2, currentPart, currentMaterial));
                        }
                    }
                }
            }
        }
        return new PhoneModelMesh(List.copyOf(tris));
    }

    private static Vertex parseVertex(String token, List<float[]> positions, List<float[]> normals, List<float[]> uvs) {
        String[] parts = token.split("/");
        int vi = Integer.parseInt(parts[0]) - 1;
        float[] pos = positions.get(vi);

        float u = 0f;
        float v = 0f;
        if (parts.length > 1 && !parts[1].isEmpty()) {
            int ti = Integer.parseInt(parts[1]) - 1;
            if (ti >= 0 && ti < uvs.size()) {
                float[] uv = uvs.get(ti);
                u = uv[0];
                v = 1.0f - uv[1];
            }
        }

        float nx = 0f;
        float ny = 0f;
        float nz = 1f;
        if (parts.length > 2 && !parts[2].isEmpty()) {
            int ni = Integer.parseInt(parts[2]) - 1;
            if (ni >= 0 && ni < normals.size()) {
                float[] norm = normals.get(ni);
                nx = norm[0];
                ny = norm[1];
                nz = norm[2];
            }
        }
        return new Vertex(pos[0], pos[1], pos[2], nx, ny, nz, u, v);
    }
}
