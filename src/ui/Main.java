package ui;

import web.AdminPortalServer;

public class Main {
    public static void main(String[] args) throws Exception {
        int port = Integer.parseInt(System.getenv().getOrDefault("PORT", "8080"));
        AdminPortalServer server = new AdminPortalServer(port);
        server.start();
    }
}
