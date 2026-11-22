FROM httpd:2.4

RUN sed -i \
    -e 's/^#LoadModule proxy_module /LoadModule proxy_module /' \
    -e 's/^#LoadModule proxy_fcgi_module /LoadModule proxy_fcgi_module /' \
    /usr/local/apache2/conf/httpd.conf

COPY frontend/ /usr/local/apache2/htdocs/
COPY docker/lab2.conf /usr/local/apache2/conf/extra/lab2.conf

RUN printf '\nInclude conf/extra/lab2.conf\n' \
    >> /usr/local/apache2/conf/httpd.conf