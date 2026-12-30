package io.github.idean3885.grpcvsrest.identity.rest;

import io.github.idean3885.grpcvsrest.identity.application.ProfileClient;
import io.github.idean3885.grpcvsrest.identity.application.Transport;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.client5.http.impl.io.PoolingHttpClientConnectionManagerBuilder;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.support.RestClientAdapter;
import org.springframework.web.service.invoker.HttpServiceProxyFactory;

/** REST 호출. 커넥션 수를 실험 조건으로 바꾸려고 커넥션 풀을 직접 만든다. */
@Component
class RestProfileClient implements ProfileClient {

  private final ProfileHttpApi api;

  RestProfileClient(RestClient.Builder builder, ProfileRestProperties properties) {
    var connections =
        PoolingHttpClientConnectionManagerBuilder.create()
            .setMaxConnTotal(properties.maxConnections())
            .setMaxConnPerRoute(properties.maxConnections())
            .build();
    var httpClient = HttpClients.custom().setConnectionManager(connections).build();
    var restClient =
        builder
            .baseUrl(properties.baseUrl())
            .requestFactory(new HttpComponentsClientHttpRequestFactory(httpClient))
            .build();
    this.api =
        HttpServiceProxyFactory.builderFor(RestClientAdapter.create(restClient))
            .build()
            .createClient(ProfileHttpApi.class);
  }

  @Override
  public Transport transport() {
    return Transport.REST;
  }

  @Override
  public ProfileSummary list(int size) {
    var page = api.list(size);
    var first = page.profiles().isEmpty() ? null : page.profiles().getFirst().nickname();
    return new ProfileSummary(page.total(), first);
  }
}
