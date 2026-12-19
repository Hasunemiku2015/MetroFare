package com.hasunemiku2015.metrofare.lookuptables.datatables;

import com.hasunemiku2015.metrofare.MetroFare;
import de.vogella.algorithms.dijkstra.engine.DijkstraAlgorithm;
import de.vogella.algorithms.dijkstra.model.Edge;
import de.vogella.algorithms.dijkstra.model.Graph;
import de.vogella.algorithms.dijkstra.model.Vertex;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.security.spec.InvalidKeySpecException;
import java.util.*;

public class DataTable {
    private static final String HASH_ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String HASH_PREFIX = "pbkdf2";
    private static final int HASH_ITERATIONS = 100_000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;

    //Var
    private Graph graph;
    private final String name;
    private String passwordHash;
    private int baseFare;
    private int sameStationFare;

    //FileIO
    protected DataTable(File file) throws IOException {
        //Return if not CSV file
        if (!file.getName().endsWith(".csv")) {
            throw new FileNotFoundException();
        }

        name = file.getName().replace(".csv", "");
        baseFare = 0;
        sameStationFare = 0;
        ObjInit();

        try (Scanner sc = new Scanner(file)) {
            while (sc.hasNextLine()) {
                String line = sc.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }
                if (line.startsWith("Edge Name,")) {
                    break;
                }
                String[] header = line.split(",", 2);
                if (header.length < 2) {
                    continue;
                }
                String key = header[0].trim();
                String value = header[1].trim();
                switch (key) {
                    case "PasswordHash:":
                        passwordHash = value;
                        break;
                    case "Password:":
                        // Migrate legacy plaintext password to salted PBKDF2 hash on next save
                        passwordHash = hashPassword(value.replace(" ", ""));
                        break;
                    case "BaseFare:":
                        baseFare = Integer.parseInt(value);
                        break;
                    case "SameStationFare:":
                        sameStationFare = Integer.parseInt(value);
                        break;
                }
            }

            while (sc.hasNextLine()) {
                String line = sc.nextLine().trim();
                if (line.isEmpty()) {
                    continue;
                }
                //name,from,to,weight
                String[] data = line.split(",");
                if (data.length < 4) {
                    continue;
                }
                //create Edge
                addEdge(data[0], data[1], data[2], Integer.parseInt(data[3]));
            }
        }
    }

    protected DataTable(String name, String password) throws IOException {
        this(name, password, 0, 0);
    }

    protected DataTable(String name, String password, int baseFare, int sameStationFare) throws IOException {
        this.name = name;
        this.passwordHash = hashPassword(password);
        this.baseFare = baseFare;
        this.sameStationFare = sameStationFare;

        File file = new File(MetroFare.PLUGIN.getDataFolder() + "/DataTables", name + ".csv");
        file.createNewFile();
        ObjInit();
    }

    protected void exportToCSV() throws IOException {
        File file = new File(MetroFare.PLUGIN.getDataFolder() + "/DataTables", name + ".csv");
        try (BufferedWriter writer = new BufferedWriter(new FileWriter(file, false))) {
            writer.write("PasswordHash:," + passwordHash);
            writer.newLine();
            writer.write("BaseFare:," + baseFare);
            writer.newLine();
            writer.write("SameStationFare:," + sameStationFare);
            writer.newLine();
            writer.write("Edge Name,Source Node,Destination Node,Weight");
            writer.newLine();
            for (Edge e : graph.getEdges()) {
                String sb = e.getId() + "," + e.getSource().getName() + ","
                        + e.getDestination().getName() + "," + e.getWeight();
                writer.write(sb);
                writer.newLine();
            }
        }
    }

    //Password hashing helpers
    private static String hashPassword(String password) {
        byte[] salt = new byte[SALT_BYTES];
        new SecureRandom().nextBytes(salt);
        byte[] hash = pbkdf2(password.toCharArray(), salt, HASH_ITERATIONS, HASH_BITS);
        return HASH_PREFIX + "$" + HASH_ITERATIONS + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(hash);
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations, int keyBits) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyBits);
            SecretKeyFactory skf = SecretKeyFactory.getInstance(HASH_ALGORITHM);
            return skf.generateSecret(spec).getEncoded();
        } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
            throw new IllegalStateException("Failed to hash DataTable password", e);
        }
    }

    //Object methods
    private void ObjInit() {
        List<Vertex> vert = new ArrayList<>();
        List<Edge> edges = new ArrayList<>();
        graph = new Graph(vert, edges);
    }

    @SuppressWarnings("DuplicatedCode")
    protected void addEdge(String Name, String source, String destination, int weight) {
        if (source.equals(destination)) {
            return;
        }

        List<Vertex> vertexList = graph.getVertexes();
        List<Edge> edgeList = graph.getEdges();

        Vertex v0 = null;
        Vertex v1 = null;

        for (Vertex v : graph.getVertexes()) {
            if (v.getName().equals(source)) {
                v0 = v;
            }

            if (v.getName().equals(destination)) {
                v1 = v;
            }
        }
        if (v0 == null) {
            v0 = new Vertex(source, source);
            vertexList.add(v0);
        }
        if (v1 == null) {
            v1 = new Vertex(destination, destination);
            vertexList.add(v1);
        }

        Edge e = new Edge(Name, v0, v1, weight);
        edgeList.add(e);

        graph = new Graph(vertexList, edgeList);
    }

    protected void addEdge(String source, String destination, int weight) {
        addEdge(UUID.randomUUID().toString(), source, destination, weight);
    }

    protected void removeEdge(String source, String destination) {
        List<Vertex> vertexList = graph.getVertexes();
        List<Edge> edgeList = graph.getEdges();

        for (Edge e : edgeList) {
            if (e.getSource().getName().equals(source) && e.getDestination().getName().equals(destination)) {
                edgeList.remove(e);
                graph = new Graph(vertexList, edgeList);
                return;
            }
        }
    }

    protected boolean checkWrongPassword(String s) {
        if (passwordHash == null || s == null) {
            return true;
        }
        String[] parts = passwordHash.split("\\$");
        if (parts.length != 4 || !HASH_PREFIX.equals(parts[0])) {
            return true;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expectedHash = Base64.getDecoder().decode(parts[3]);
            byte[] actualHash = pbkdf2(s.toCharArray(), salt, iterations, expectedHash.length * 8);
            return !MessageDigest.isEqual(expectedHash, actualHash);
        } catch (IllegalArgumentException e) {
            return true;
        }
    }

    public int getBaseFareRaw() {
        return baseFare;
    }

    public double getBaseFare() {
        return baseFare / 1000.0;
    }

    public void setBaseFare(int baseFare) {
        this.baseFare = baseFare;
    }

    public int getSameStationFareRaw() {
        return sameStationFare;
    }

    public double getSameStationFare() {
        return sameStationFare / 1000.0;
    }

    public void setSameStationFare(int sameStationFare) {
        this.sameStationFare = sameStationFare;
    }

    public List<Vertex> getVertices() {
        return graph.getVertexes();
    }

    public String getName() {
        return name;
    }

    @SuppressWarnings("DuplicatedCode")
    public double ComputeFare(String from, String to) {
        Vertex source = null;
        Vertex target = null;

        for (Vertex v : graph.getVertexes()) {
            if (v.getName().equals(from)) {
                source = v;
            }

            if (v.getName().equals(to)) {
                target = v;
            }
        }

        if (source != null && target != null) {
            if (source.equals(target)) {
                return sameStationFare / 1000.0;
            }

            DijkstraAlgorithm algo = new DijkstraAlgorithm(graph);
            algo.execute(source);
            int dist = algo.getShortestDistance(target);
            if (dist < Integer.MAX_VALUE) {
                return (baseFare + dist) / 1000.0;
            }
        }
        return -1;
    }
}
