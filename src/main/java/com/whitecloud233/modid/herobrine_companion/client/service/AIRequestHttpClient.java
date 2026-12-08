package com.whitecloud233.modid.herobrine_companion.client.service;

import java.io.IOException;
import java.net.Authenticator;
import java.net.CookieHandler;
import java.net.ProxySelector;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;

/** Authorization is checked at dispatch, without holding the policy lock while a response streams. */
final class AIRequestHttpClient extends HttpClient {
    private final HttpClient delegate;
    private final AIRequestContext context;
    private final java.util.function.BooleanSupplier dispatchAllowed;

    AIRequestHttpClient(HttpClient delegate, AIRequestContext context) {
        this(delegate, context, () -> true);
    }

    AIRequestHttpClient(HttpClient delegate, AIRequestContext context, java.util.function.BooleanSupplier dispatchAllowed) {
        this.delegate = delegate;
        this.context = context;
        this.dispatchAllowed = dispatchAllowed;
    }

    @Override public <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler) throws IOException, InterruptedException {
        try { return sendAsync(request, handler).get(); }
        catch (ExecutionException error) {
            if (error.getCause() instanceof RuntimeException runtime) throw runtime;
            if (error.getCause() instanceof IOException io) throw io;
            throw new IOException(error.getCause());
        }
    }

    @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> handler) {
        return context.dispatch(() -> {
            if (!dispatchAllowed.getAsBoolean()) throw new java.util.concurrent.CancellationException("DISPATCH_NOT_ALLOWED");
            return delegate.sendAsync(request, handler);
        });
    }

    @Override public <T> CompletableFuture<HttpResponse<T>> sendAsync(HttpRequest request, HttpResponse.BodyHandler<T> handler,
                                                                    HttpResponse.PushPromiseHandler<T> pushHandler) {
        return context.dispatch(() -> {
            if (!dispatchAllowed.getAsBoolean()) throw new java.util.concurrent.CancellationException("DISPATCH_NOT_ALLOWED");
            return delegate.sendAsync(request, handler, pushHandler);
        });
    }

    @Override public Optional<CookieHandler> cookieHandler() { return delegate.cookieHandler(); }
    @Override public Optional<Duration> connectTimeout() { return delegate.connectTimeout(); }
    @Override public Redirect followRedirects() { return delegate.followRedirects(); }
    @Override public Optional<ProxySelector> proxy() { return delegate.proxy(); }
    @Override public SSLContext sslContext() { return delegate.sslContext(); }
    @Override public SSLParameters sslParameters() { return delegate.sslParameters(); }
    @Override public Optional<Authenticator> authenticator() { return delegate.authenticator(); }
    @Override public Version version() { return delegate.version(); }
    @Override public Optional<Executor> executor() { return delegate.executor(); }
}
