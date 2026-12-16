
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
            "SET user:1 Jaykumar",
            "SET user:2 Anushka",
            "SET user:3 Yash",
            "SET project Elysium",
            "SET language Java",
            "SET framework SpringBoot",

            // LIST
            "RPUSH verify_list Java Spring React",
            "LRANGE verify_list 0 -1",
            "LLEN verify_list",
            "RPUSH tasks task1 task2 task3 task4 task5",
            "LRANGE tasks 0 -1",
            "LPUSH notifications login update deployment",
            "LRANGE notifications 0 -1",

            // SET
            "SADD verify_set Java Python TypeScript",
            "SMEMBERS verify_set",
            "SISMEMBER verify_set Java",
            "SADD technologies Java SpringBoot React MySQL Redis",
            "SMEMBERS technologies",

            // HASH
            "HSET verify_hash name Elysium",
            "HSET verify_hash version 1.0",
            "HSET verify_hash language Java",
            "HGETALL verify_hash",
            "HSET user:101 name Jaykumar",
            "HSET user:101 role Developer",
            "HSET user:101 city Pune",
            "HGETALL user:101",
            "HSET server:info name Elysium",
            "HSET server:info port 6379",
            "HSET server:info status running",
            "HGETALL server:info",

            // TTL
            "EXPIRE verify_string 120",
            "TTL verify_string",
            "SET temporary_key expires_soon",
            "EXPIRE temporary_key 60",
            "TTL temporary_key",

            // MORE STRING DATA
            "SET cache:home dashboard_data",
            "SET cache:users user_data",
            "SET cache:products product_data",
            "SET cache:analytics analytics_data",
            "SET session:101 active",
            "SET session:102 active",
            "SET session:103 inactive",

            // VERIFY DATA
            "GET project",
            "GET language",
            "GET framework",
            "GET user:1",
            "GET user:2",
            "GET user:3"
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
            System.out.println("       ELYSIUM TEST CLIENT");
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
            System.out.println("     TEST DATA INSERTION DONE");
            System.out.println("================================");

        } catch (Exception e) {
            System.err.println("Client error: " + e.getMessage());
            e.printStackTrace();
        }
    }
}
