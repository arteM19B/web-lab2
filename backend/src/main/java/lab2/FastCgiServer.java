package lab2;

import com.fastcgi.FCGIInterface;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.List;
import java.util.ArrayList;
import java.util.StringJoiner;


public final class FastCgiServer {
    private static final List<checkResult> HISTORY = new ArrayList<>();

    public static void main(String[] args) {
        FCGIInterface fcgi = new FCGIInterface();


        while (fcgi.FCGIaccept() >= 0) {
            long startedAt = System.nanoTime();

            String method = System.getProperty("REQUEST_METHOD");
            String query = System.getProperty("QUERY_STRING");
            String requestUri = System.getProperty("REQUEST_URI", "");
            String uri = requestUri.split("\\?", 2)[0];

            if ("GET".equals(method) && "/api/history".equals(uri)) {
                StringJoiner items = new StringJoiner(",", "{\"history\":[", "]}");
                for (checkResult result : HISTORY) {
                    items.add(resultToJson(result));
                }
                sendJson(200, items.toString());
                continue;
            }

            if (!"/api/history".equals(uri) && !"/api/check".equals(uri)) {
                sendJson(404, "{\"error\":\"Неизвестный путь\"}");
                continue;
            }

            if (!"GET".equals(method)) {
                sendJson(405, "{\"error\":\"Допустим только GET\"}");
                continue;
            }

            String successBody = null;
            try {
                CheckRequest request = parseAndValidate(query);
                boolean hit = checkPoint(request.x, request.y, request.r);
                String checkedAt = Instant.now().toString();
                double processingTimeMs = (System.nanoTime() - startedAt) / 1_000_000.0;
                checkResult result = new checkResult(request.x, request.y, request.r, hit, checkedAt, processingTimeMs);
                HISTORY.add(result);
                successBody = resultToJson(result);
                sendJson(200, successBody);
            } catch (BadRequestException e) {
                sendJson(400, "{\"error\":\"" + e.getMessage() + "\"}");
            }
        }
    }

    private static boolean checkPoint(int x, double y, double r) {
        boolean rectangle = x >= 0 && x <= r && y >= -r && y <= 0;
        boolean quarterCircle = x <= 0 && y <= 0
                && x * x + y * y <= (r / 2) * (r / 2);
        boolean triangle = x <= 0 && y >= 0 && y <= x + r;

        return rectangle || quarterCircle || triangle;
    }

    private static String resultToJson(checkResult result) {
        return "{\"x\":" + result.x()
                + ",\"y\":" + result.y()
                + ",\"r\":" + result.r()
                + ",\"hit\":" + result.hit()
                + ",\"checkedAt\":\"" + result.checkedAt() + "\""
                + ",\"processingTimeMs\":" + result.processingTimeMs()
                + "}";
    }

    private static void sendJson(int status, String body) {
        String reason = switch (status) {
            case 200 -> "OK";
            case 400 -> "Bad Request";
            case 404 -> "Not Found";
            case 405 -> "Method Not Allowed";
            default -> "Internal Server Error";
        };

        System.out.print("Status: " + status + " " + reason + "\r\n");
        System.out.print("Content-Type: application/json; charset=UTF-8\r\n");
        System.out.print("Cache-Control: no-store\r\n");
        if (status == 405) {
            System.out.print("Allow: GET\r\n");
        }
        System.out.print("\r\n");
        System.out.print(body);
        System.out.flush();
    }

    record checkResult(int x, double y, double r, boolean hit,
                       String checkedAt, double processingTimeMs) {}

    private static CheckRequest parseAndValidate(String query) throws BadRequestException {
        String xRaw = null;
        String yRaw = null;
        String rRaw = null;
        if (query != null && !query.isEmpty()) {
            String[] pairs = query.split("&", -1);
            for (String pair : pairs) {
                String[] parts = pair.split("=", 2);
                if (parts.length == 2) {
                    String name = parts[0];
                    String value = parts[1];

                    try {
                        name = URLDecoder.decode(name, StandardCharsets.UTF_8);
                        value = URLDecoder.decode(value, StandardCharsets.UTF_8);
                    } catch (IllegalArgumentException e) {
                        throw new BadRequestException("Неправильно сформированный запрос");
                    }

                    if ("x".equals(name)) {
                        if (xRaw != null) {
                            throw new BadRequestException("Дубликат X в запросе");
                        } else {
                            xRaw = value;
                        }
                    } else if ("y".equals(name)) {
                        if (yRaw != null) {
                            throw new BadRequestException("Дубликат Y в запросе");
                        } else {
                            yRaw = value;
                        }
                    } else if ("r".equals(name)) {
                        if (rRaw != null) {
                            throw new BadRequestException("Дубликат R в запросе");
                        } else {
                            rRaw = value;
                        }
                    } else {
                        throw new BadRequestException("Неправильно сформированный запрос");
                    }
                } else {
                    throw new BadRequestException("Неправильно сформированный запрос");
                }
            }
        }
        if (xRaw == null || yRaw == null || rRaw == null) {
            throw new BadRequestException("Один или несколько параметров запроса пропущен");
        }

        try {
            int x = Integer.parseInt(xRaw);
            double y = Double.parseDouble(yRaw);
            double r = Double.parseDouble(rRaw);

            if (x > 3 || x < -5) {
                throw new BadRequestException("X должен быть в интервале [-5; 3]");
            } else if (y >= 5 || y <= -5) {
                throw new BadRequestException("Y должен быть в интервале (-5; 5)");
            } else if (!Double.isFinite(y)) {
                throw new BadRequestException("Y не является конечным числом");
            } else if (r != 1 && r != 1.5 && r != 2 && r != 2.5 && r != 3) {
                throw new BadRequestException("R должен быть одним из: 1, 1.5, 2, 2.5, 3");
            }
            return new CheckRequest(x, y, r);
        } catch (NumberFormatException e) {
            throw new BadRequestException("Неправильный тип чисел");
        }
    }

    private static final class BadRequestException extends Exception {
        BadRequestException(String message) {
            super(message);
        }
    }

    private record CheckRequest(int x, double y, double r) {}
}