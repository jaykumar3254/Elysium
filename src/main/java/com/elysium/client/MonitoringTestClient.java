
package com.elysium.client;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.net.Socket;

public class MonitoringTestClient {

    public static void main(String[] args) {

        String[] commands = {
            // STRING
            "SET verify_string Elysium",
            "GET verify_string",

            // LIST
            "RPUSH verify_list Java Spring React",
            "LRANGE verify_list 0 -1",
            "LLEN verify_list",

            // SET
            "SADD verify_set Java Python TypeScript",
            "SMEMBERS verify_set",
            "SISMEMBER verify_set Java",

            // HASH
            "HSET verify_hash name Elysium",
            "HSET verify_hash version 1.0",
            "HGETALL verify_hash",

            // TTL
            "EXPIRE verify_string 120",
            "TTL verify_string"
        };

        try (
            Socket socket = new Socket("localhost", 6379);

            PrintWriter writer = new PrintWriter(
                socket.getOutputStream(), true
            );

            BufferedReader reader = new BufferedReader(
                new InputStreamReader(socket.getInputStream())
            )
        ) {
            System.out.println("================================");
            System.out.println("     ELYSIUM VERIFICATION");
            System.out.println("================================");

            for (String command : commands) {

                System.out.println("\nCommand: " + command);

                writer.println(command);

                String response = reader.readLine();

                if (response == null) {
                    System.out.println("Server closed the connection.");
                    break;
                }

                System.out.println("Response: " + response);
            }

            System.out.println("\n================================");
            System.out.println("Verification commands completed.");
            System.out.println("================================");

        } catch (Exception e) {
            System.err.println("Client error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
