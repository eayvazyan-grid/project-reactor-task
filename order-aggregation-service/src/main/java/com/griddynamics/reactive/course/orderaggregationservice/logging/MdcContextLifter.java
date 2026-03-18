package com.griddynamics.reactive.course.orderaggregationservice.logging;

import org.reactivestreams.Subscription;
import org.slf4j.MDC;
import reactor.core.CoreSubscriber;
import reactor.util.context.Context;

/**
 * Reactor operator hook that copies values from the Reactor {@link Context} into SLF4J MDC
 * before every signal (onSubscribe, onNext, onError, onComplete).
 *
 * <p>Because Reactor may switch threads between operators, MDC (which is ThreadLocal) needs
 * to be refreshed on each step.  This lifter is registered globally via
 * {@link reactor.core.publisher.Hooks#onEachOperator} in the application startup.
 */
public class MdcContextLifter<T> implements CoreSubscriber<T> {

    public static final String MDC_CONTEXT_REACTOR_KEY = MdcContextLifter.class.getName();
    static final String REQUEST_ID = "requestId";

    private final CoreSubscriber<T> coreSubscriber;

    public MdcContextLifter(CoreSubscriber<T> coreSubscriber) {
        this.coreSubscriber = coreSubscriber;
    }

    @Override
    public void onSubscribe(Subscription s) {
        copyToMdc(currentContext());
        coreSubscriber.onSubscribe(s);
    }

    @Override
    public void onNext(T t) {
        copyToMdc(currentContext());
        coreSubscriber.onNext(t);
    }

    @Override
    public void onError(Throwable throwable) {
        copyToMdc(currentContext());
        coreSubscriber.onError(throwable);
    }

    @Override
    public void onComplete() {
        copyToMdc(currentContext());
        coreSubscriber.onComplete();
    }

    @Override
    public Context currentContext() {
        return coreSubscriber.currentContext();
    }

    private void copyToMdc(Context context) {
        if (context.hasKey(REQUEST_ID)) {
            MDC.put(REQUEST_ID, context.get(REQUEST_ID));
        } else {
            MDC.remove(REQUEST_ID);
        }
    }
}
