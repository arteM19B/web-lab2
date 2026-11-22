package lab2;

import com.fastcgi.FCGIInterface;


public final class FastCgiServer {
    public static void main(String[] args) {
        FCGIInterface fcgi = new FCGIInterface();

        while (fcgi.FCGIaccept() >= 0) {
            System.out.println("Content-Type: application/json; charset=UTF-8\r\n\r\n");
            System.out.println("{\"status\":\"ok\"}");
            System.out.flush();
        }
    }
}