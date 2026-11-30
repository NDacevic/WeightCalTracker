FROM alpine:3
RUN apk add --no-cache socat
USER nobody
# Passes connections on to the editor, and nowhere else.
CMD ["socat", "TCP-LISTEN:8080,fork,reuseaddr", "TCP:dev:8080"]
