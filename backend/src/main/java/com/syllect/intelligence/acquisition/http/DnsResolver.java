package com.syllect.intelligence.acquisition.http;

import java.net.InetAddress;
import java.net.UnknownHostException;
import org.springframework.stereotype.Component;

public interface DnsResolver {

    InetAddress[] resolve(String host) throws UnknownHostException;

    @Component
    class SystemDnsResolver implements DnsResolver {
        @Override
        public InetAddress[] resolve(String host) throws UnknownHostException {
            return InetAddress.getAllByName(host);
        }
    }
}
