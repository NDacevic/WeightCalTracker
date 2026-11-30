FROM alpine:3
RUN apk add --no-cache squid
COPY squid.conf /etc/squid/squid.conf
COPY allowed-domains.txt /etc/squid/allowed-domains.txt
EXPOSE 3128
CMD ["squid", "-N", "-f", "/etc/squid/squid.conf"]
