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
            String xRaw = null;
            String yRaw = null;
            String rRaw = null;

            boolean duplicate = false;
            boolean malformed = false;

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
            if ("GET".equals(method) && !"/api/check".equals(uri)) {
                sendJson(404, "{\"error\":\"Неизвестный путь\"}");
                continue;
            }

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
                            malformed = true;
                            continue;
                        }

                        if ("x".equals(name)) {
                            if (xRaw != null) {
                                duplicate = true;
                            } else {
                                xRaw = value;
                            }
                        } else if ("y".equals(name)) {
                            if (yRaw != null) {
                                duplicate = true;
                            } else {
                                yRaw = value;
                            }
                        } else if ("r".equals(name)) {
                            if (rRaw != null) {
                                duplicate = true;
                            } else {
                                rRaw = value;
                            }
                        } else {
                            malformed = true;
                        }
                    } else {
                        malformed = true;
                    }
                }
            }
            boolean missing = xRaw == null || yRaw == null || rRaw == null;

            String successBody = null;

            boolean invalidNumber = false;
            boolean invalidValue = false;
            if ("GET".equals(method) && !missing && !malformed && !duplicate) {
                try {
                    int x = Integer.parseInt(xRaw);
                    double y = Double.parseDouble(yRaw);
                    double r = Double.parseDouble(rRaw);

                    if ((x > 3 || x < -5) || ((y >= 5 || y <= -5) || !Double.isFinite(y)) || (r != 1 &&
                            r != 1.5 && r != 2 && r != 2.5 && r != 3)) {
                        invalidValue = true;
                    } else {
                        boolean hit = checkPoint(x, y, r);
                        String checkedAt = Instant.now().toString();
                        double processingTimeMs = (System.nanoTime() - startedAt) / 1_000_000.0;
                        checkResult result = new checkResult(x, y, r, hit, checkedAt, processingTimeMs);
                        HISTORY.add(result);
                        successBody = resultToJson(result);
                    }
                } catch (NumberFormatException e) {
                    invalidNumber = true;
                }
            }

            boolean badRequest = invalidNumber || invalidValue || missing || malformed || duplicate;
            int status = !"GET".equals(method) ? 405 : badRequest ? 400 : 200;
            String body = status == 200 ? successBody : "{\"error\":\"Некорректный запрос\"}";
            sendJson(status, body);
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
}