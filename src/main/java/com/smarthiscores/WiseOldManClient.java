package com.smarthiscores;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;
import javax.imageio.ImageIO;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.Builder;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

@Slf4j
@Singleton
public class WiseOldManClient
{
	private static final String BASE_URL = "https://api.wiseoldman.net/v2/players/";
	private static final String USER_AGENT = "SmartHiscores-RuneLite-Plugin/1.0";

	private final OkHttpClient okHttpClient;
	private final Gson gson;

	@Getter
	@Builder(toBuilder = true)
	public static class WomStats
	{
		private final boolean found;
		private final String displayName;
		private final double ehp;
		private final double ehb;
		private final double ttm;
		private final double tt200m;
		private final String country;
		private final String clanName;
		private final String clanRole;
		private final int clanMembers;
		private final BufferedImage clanAvatar;

		public static WomStats notFound()
		{
			return WomStats.builder().found(false).build();
		}
	}

	@Inject
	public WiseOldManClient(OkHttpClient okHttpClient, Gson gson)
	{
		this.okHttpClient = okHttpClient;
		this.gson = gson;
	}

	/**
	 * Fetches EHB, EHP, and Time to Max immediately from /v2/players/{username},
	 * delivering them as soon as that single call returns, and then asynchronously
	 * enriches with clan info/avatar without ever blocking EHB/EHP/TTM.
	 */
	public void fetchPlayerProgressive(String username, Consumer<WomStats> onUpdate)
	{
		String encoded = URLEncoder.encode(username.trim(), StandardCharsets.UTF_8).replace("+", "%20");
		fetchJsonObjectAsync(BASE_URL + encoded).thenAccept(obj -> {
			if (obj == null)
			{
				onUpdate.accept(WomStats.notFound());
				return;
			}

			WomStats base = WomStats.builder()
				.found(true)
				.displayName(getString(obj, "displayName", null))
				.ehp(getDouble(obj, "ehp"))
				.ehb(getDouble(obj, "ehb"))
				.ttm(getDouble(obj, "ttm"))
				.tt200m(getDouble(obj, "tt200m"))
				.country(getString(obj, "country", null))
				.build();

			// Deliver EHB/EHP/TTM immediately!
			onUpdate.accept(base);

			// Enrich with clan & avatar in background without blocking core stats
			fetchJsonArrayAsync(BASE_URL + encoded + "/groups").thenAccept(groups -> {
				if (groups == null || groups.size() == 0)
				{
					return;
				}
				JsonObject bestMembership = null;
				int bestScore = -1;
				for (JsonElement el : groups)
				{
					if (!el.isJsonObject())
					{
						continue;
					}
					JsonObject m = el.getAsJsonObject();
					if (!m.has("group") || !m.get("group").isJsonObject())
					{
						continue;
					}
					JsonObject g = m.getAsJsonObject("group");
					int score = getInt(g, "memberCount", 0) + (getBool(g, "verified") ? 10000 : 0);
					if (score > bestScore)
					{
						bestScore = score;
						bestMembership = m;
					}
				}
				if (bestMembership == null)
				{
					return;
				}

				String clanRole = getString(bestMembership, "role", null);
				JsonObject g = bestMembership.getAsJsonObject("group");
				String clanName = getString(g, "name", null);
				int clanMembers = getInt(g, "memberCount", 0);

				WomStats withClan = base.toBuilder()
					.clanName(clanName)
					.clanRole(clanRole)
					.clanMembers(clanMembers)
					.build();
				onUpdate.accept(withClan);

				String profileImg = getString(g, "profileImage", null);
				String bannerImg = getString(g, "bannerImage", null);
				String imageUrl = isSupportedImageUrl(profileImg)
					? profileImg
					: (isSupportedImageUrl(bannerImg) ? bannerImg : null);

				if (imageUrl != null)
				{
					fetchImageAsync(imageUrl).thenAccept(img -> {
						if (img != null)
						{
							onUpdate.accept(withClan.toBuilder().clanAvatar(img).build());
						}
					});
				}
			});
		});
	}

	private static boolean isSupportedImageUrl(String url)
	{
		if (url == null || url.isEmpty())
		{
			return false;
		}
		String lower = url.toLowerCase();
		return lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") || lower.endsWith(".gif");
	}

	private CompletableFuture<JsonObject> fetchJsonObjectAsync(String url)
	{
		CompletableFuture<JsonObject> future = new CompletableFuture<>();
		Request request = new Request.Builder()
			.url(url)
			.header("Accept", "application/json")
			.header("User-Agent", USER_AGENT)
			.get()
			.build();

		okHttpClient.newCall(request).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				log.debug("WOM request failed for {}: {}", url, e.getMessage());
				future.complete(null);
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				try (Response res = response)
				{
					if (!res.isSuccessful() || res.body() == null)
					{
						log.debug("WOM HTTP {} for {}", res.code(), url);
						future.complete(null);
						return;
					}
					String bodyStr = res.body().string();
					future.complete(gson.fromJson(bodyStr, JsonObject.class));
				}
				catch (Exception ex)
				{
					log.debug("WOM parse error for {}: {}", url, ex.getMessage());
					future.complete(null);
				}
			}
		});
		return future;
	}

	private CompletableFuture<JsonArray> fetchJsonArrayAsync(String url)
	{
		CompletableFuture<JsonArray> future = new CompletableFuture<>();
		Request request = new Request.Builder()
			.url(url)
			.header("Accept", "application/json")
			.header("User-Agent", USER_AGENT)
			.get()
			.build();

		okHttpClient.newCall(request).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				future.complete(null);
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				try (Response res = response)
				{
					if (!res.isSuccessful() || res.body() == null)
					{
						future.complete(null);
						return;
					}
					String bodyStr = res.body().string();
					future.complete(gson.fromJson(bodyStr, JsonArray.class));
				}
				catch (Exception ex)
				{
					future.complete(null);
				}
			}
		});
		return future;
	}

	private CompletableFuture<BufferedImage> fetchImageAsync(String url)
	{
		CompletableFuture<BufferedImage> future = new CompletableFuture<>();
		Request request = new Request.Builder()
			.url(url)
			.header("User-Agent", USER_AGENT)
			.get()
			.build();

		okHttpClient.newCall(request).enqueue(new Callback()
		{
			@Override
			public void onFailure(Call call, IOException e)
			{
				future.complete(null);
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				try (Response res = response)
				{
					ResponseBody body = res.body();
					if (!res.isSuccessful() || body == null)
					{
						future.complete(null);
						return;
					}
					try (InputStream is = body.byteStream())
					{
						future.complete(ImageIO.read(is));
					}
				}
				catch (Exception ex)
				{
					future.complete(null);
				}
			}
		});
		return future;
	}

	private static double getDouble(JsonObject obj, String key)
	{
		if (obj.has(key) && !obj.get(key).isJsonNull())
		{
			try
			{
				return obj.get(key).getAsDouble();
			}
			catch (Exception ignored)
			{
			}
		}
		return 0.0;
	}

	private static int getInt(JsonObject obj, String key, int def)
	{
		if (obj.has(key) && !obj.get(key).isJsonNull())
		{
			try
			{
				return obj.get(key).getAsInt();
			}
			catch (Exception ignored)
			{
			}
		}
		return def;
	}

	private static boolean getBool(JsonObject obj, String key)
	{
		if (obj.has(key) && !obj.get(key).isJsonNull())
		{
			try
			{
				return obj.get(key).getAsBoolean();
			}
			catch (Exception ignored)
			{
			}
		}
		return false;
	}

	private static String getString(JsonObject obj, String key, String def)
	{
		if (obj.has(key) && !obj.get(key).isJsonNull())
		{
			return obj.get(key).getAsString();
		}
		return def;
	}
}
