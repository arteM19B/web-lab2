FROM eclipse-temurin:17-jdk

WORKDIR /app

COPY lib/fastcgi-lib.jar lib/fastcgi-lib.jar
COPY src/main/java/ src/main/java/

RUN mkdir -p classes \
    && javac -encoding UTF-8 \
       -cp lib/fastcgi-lib.jar \
       -d classes \
       src/main/java/lab2/FastCgiServer.java

EXPOSE 9000

CMD ["java", "-DFCGI_PORT=9000", "-cp", "classes:lib/fastcgi-lib.jar", "lab2.FastCgiServer"]