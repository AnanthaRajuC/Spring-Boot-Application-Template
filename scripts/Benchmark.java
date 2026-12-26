import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A small load test of a running application: throughput and latency of the requests that matter, with no tools to
 * install. See documents/PERFORMANCE.md.
 *
 * <pre>java scripts/Benchmark.java http://localhost:8080 admin the-admin-password [requests] [concurrency]</pre>
 *
 * The account needs ROLE_ADMIN, and its rate limit (sbat.rate-limit.professional) has to be above the number of
 * requests.
 */
public class Benchmark
{
	private static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

	public static void main(String[] args) throws Exception
	{
		if (args.length < 3)
		{
			System.err.println("Usage: java scripts/Benchmark.java <base url> <admin username> <password> [requests=2000] [concurrency=16]");
			System.exit(2);
		}

		String base = args[0];
		int requests = args.length > 3 ? Integer.parseInt(args[3]) : 2000;
		int concurrency = args.length > 4 ? Integer.parseInt(args[4]) : 16;

		String credentials = "{\"username\":\"" + args[1] + "\",\"password\":\"" + args[2] + "\"}";
		Supplier<HttpRequest> login = () -> post(base + "/api/v1/auth/login", credentials);
		String token = field(send(login.get()), "authenticationToken");

		// Warm up, so that the numbers are not those of a JVM that has just started.
		run("warm up", requests, concurrency, () -> get(base + "/api/v1/persons", token), false);

		System.out.printf("%d requests each, %d at a time%n%n", requests, concurrency);
		System.out.println("| Request | Requests/s | p50 ms | p95 ms | p99 ms | Errors |");
		System.out.println("|---|---|---|---|---|---|");
		run("Public endpoint", requests, concurrency, () -> get(base + "/api/generic-hello", null), true);
		run("Own user record (JWT)", requests, concurrency, () -> get(base + "/api/v1/user/username/" + args[1], token), true);
		run("Person list, cached (JWT)", requests, concurrency, () -> get(base + "/api/v1/persons", token), true);
		run("User list (JWT)", requests, concurrency, () -> get(base + "/rbac/user", token), true);
		// Password hashing is slow on purpose, so fewer of these.
		run("Login", Math.max(1, requests / 10), concurrency, login, true);
	}

	private static void run(String name, int requests, int concurrency, Supplier<HttpRequest> request, boolean report) throws Exception
	{
		long[] nanos = new long[requests];
		int errors = 0;
		long started = System.nanoTime();

		try (var pool = Executors.newFixedThreadPool(concurrency))
		{
			List<Future<Boolean>> results = new ArrayList<>();
			for (int i = 0; i < requests; i++)
			{
				int index = i;
				results.add(pool.submit(() -> {
					HttpRequest next = request.get();
					long before = System.nanoTime();
					int status = CLIENT.send(next, HttpResponse.BodyHandlers.discarding()).statusCode();
					nanos[index] = System.nanoTime() - before;
					return status == 200;
				}));
			}
			for (Future<Boolean> result : results)
			{
				errors += result.get() ? 0 : 1;
			}
		}

		double seconds = (System.nanoTime() - started) / 1e9;
		Arrays.sort(nanos);

		if (report)
		{
			System.out.printf("| %s | %.0f | %.1f | %.1f | %.1f | %d |%n", name, requests / seconds,
					percentile(nanos, 50), percentile(nanos, 95), percentile(nanos, 99), errors);
		}
	}

	private static double percentile(long[] sorted, int percent)
	{
		return sorted[Math.max(0, (int) Math.ceil(sorted.length * percent / 100.0) - 1)] / 1e6;
	}

	private static HttpRequest get(String url, String token)
	{
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30));
		if (token != null)
		{
			request.header("Authorization", "Bearer " + token);
		}
		return request.build();
	}

	private static HttpRequest post(String url, String json)
	{
		return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(30))
				.header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(json))
				.build();
	}

	private static String send(HttpRequest request) throws Exception
	{
		HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
		if (response.statusCode() != 200)
		{
			throw new IllegalStateException(request.uri() + " answered " + response.statusCode() + ": " + response.body());
		}
		return response.body();
	}

	private static String field(String json, String name)
	{
		Matcher matcher = Pattern.compile("\"" + name + "\"\\s*:\\s*\"([^\"]+)\"").matcher(json);
		if (!matcher.find())
		{
			throw new IllegalStateException("No " + name + " in " + json);
		}
		return matcher.group(1);
	}
}
