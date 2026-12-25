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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
	private static final String GROUPS_URL = "https://api.wiseoldman.net/v2/groups/";
	private static final String USER_AGENT = "SmartHiscores-RuneLite-Plugin/1.0";
	private static final Pattern DISCORD_INVITE_PATTERN = Pattern.compile(
		"(?:https?://)?(?:www\\.)?(?:discord\\.gg|discord\\.com/invite|discordapp\\.com/invite)/([A-Za-z0-9-]+)",
		Pattern.CASE_INSENSITIVE
	);
	private static final Pattern WEB_URL_PATTERN = Pattern.compile(
		"https?://[A-Za-z0-9.-]+\\.[A-Za-z]{2,}(?:/[^\\s<>\"'\\)\\]]*)?",
		Pattern.CASE_INSENSITIVE
	);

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
		private final String clanLinkUrl;
		private final String clanLinkLabel;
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
				int groupId = getInt(g, "id", 0);
				String clanName = getString(g, "name", null);
				int clanMembers = getInt(g, "memberCount", 0);
				String[] clanLink = extractClanLink(g);

				WomStats withClan = base.toBuilder()
					.clanName(clanName)
					.clanRole(clanRole)
					.clanMembers(clanMembers)
					.clanLinkUrl(clanLink != null ? clanLink[0] : null)
					.clanLinkLabel(clanLink != null ? clanLink[1] : null)
					.build();
				onUpdate.accept(withClan);

				String profileImg = getString(g, "profileImage", null);
				String bannerImg = getString(g, "bannerImage", null);
				String imageUrl = isSupportedImageUrl(profileImg)
					? profileImg
					: (isSupportedImageUrl(bannerImg) ? bannerImg : null);

				CompletableFuture<BufferedImage> imgFuture = (imageUrl != null)
					? fetchImageAsync(imageUrl)
					: CompletableFuture.completedFuture(null);
				// Always check /v2/groups/{id} if we don't yet have a Website (summary may omit socialLinks/description)
				boolean hasWebsite = clanLink != null && "Website".equals(clanLink[1]);
				CompletableFuture<String[]> linkFuture = (!hasWebsite && groupId > 0)
					? fetchJsonObjectAsync(GROUPS_URL + groupId).thenApply(WiseOldManClient::extractClanLink)
					: CompletableFuture.completedFuture(clanLink);

				CompletableFuture.allOf(imgFuture, linkFuture).thenRun(() -> {
					BufferedImage img = imgFuture.join();
					String[] resolvedLink = linkFuture.join();
					String[] finalLink = (resolvedLink != null) ? resolvedLink : clanLink;
					String finalUrl = (finalLink != null) ? finalLink[0] : null;
					String finalLabel = (finalLink != null) ? finalLink[1] : null;
					boolean linkChanged = finalUrl != null && !finalUrl.equals(withClan.getClanLinkUrl());
					if (img != null || linkChanged)
					{
						onUpdate.accept(withClan.toBuilder()
							.clanAvatar(img)
							.clanLinkUrl(finalUrl)
							.clanLinkLabel(finalLabel)
							.build());
					}
				});
			});
		});
	}

	/**
	 * Extracts the clan's preferred external link as {url, label}:
	 * 1) socialLinks.website
	 * 2) Non-Discord website URL in description
	 * 3) socialLinks.discord
	 * 4) Discord invite URL in description
	 */
	private static String[] extractClanLink(JsonObject groupObj)
	{
		if (groupObj == null)
		{
			return null;
		}
		String socialWebsite = null;
		String socialDiscord = null;
		if (groupObj.has("socialLinks") && groupObj.get("socialLinks").isJsonObject())
		{
			JsonObject links = groupObj.getAsJsonObject("socialLinks");
			socialWebsite = sanitizeWebUrl(getString(links, "website", null));
			socialDiscord = sanitizeDiscordUrl(getString(links, "discord", null));
		}

		// 1) Official Website from socialLinks
		if (socialWebsite != null)
		{
			return new String[]{ socialWebsite, "Website" };
		}

		String description = getString(groupObj, "description", null);

		// 2) Website URL inside description (excluding Discord invite links)
		if (description != null && !description.isEmpty())
		{
			Matcher webMatcher = WEB_URL_PATTERN.matcher(description);
			while (webMatcher.find())
			{
				String candidate = stripTrailingPunctuation(webMatcher.group());
				if (sanitizeDiscordUrl(candidate) == null)
				{
					String validWeb = sanitizeWebUrl(candidate);
					if (validWeb != null)
					{
						return new String[]{ validWeb, "Website" };
					}
				}
			}
		}

		// 3) Official Discord from socialLinks
		if (socialDiscord != null)
		{
			return new String[]{ socialDiscord, "Discord" };
		}

		// 4) Discord invite inside description
		if (description != null && !description.isEmpty())
		{
			Matcher discordMatcher = DISCORD_INVITE_PATTERN.matcher(description);
			if (discordMatcher.find())
			{
				String validDiscord = sanitizeDiscordUrl(discordMatcher.group());
				if (validDiscord != null)
				{
					return new String[]{ validDiscord, "Discord" };
				}
			}
		}

		return null;
	}

	private static String stripTrailingPunctuation(String url)
	{
		String s = url;
		while (s.endsWith(".") || s.endsWith(",") || s.endsWith(";") || s.endsWith("!") || s.endsWith("?"))
		{
			s = s.substring(0, s.length() - 1);
		}
		return s;
	}

	private static String sanitizeWebUrl(String raw)
	{
		if (raw == null)
		{
			return null;
		}
		String trimmed = raw.trim();
		if (trimmed.isEmpty() || trimmed.contains(" "))
		{
			return null;
		}
		String lower = trimmed.toLowerCase();
		if (!lower.startsWith("https://") && !lower.startsWith("http://"))
		{
			if (trimmed.contains(".") && !trimmed.contains(":"))
			{
				trimmed = "https://" + trimmed;
				lower = trimmed.toLowerCase();
			}
			else
			{
				return null;
			}
		}
		if (lower.startsWith("https://") || lower.startsWith("http://"))
		{
			return trimmed;
		}
		return null;
	}

	private static String sanitizeDiscordUrl(String raw)
	{
		if (raw == null)
		{
			return null;
		}
		String trimmed = raw.trim();
		if (trimmed.isEmpty())
		{
			return null;
		}
		String lower = trimmed.toLowerCase();
		if (lower.startsWith("http://"))
		{
			trimmed = "https://" + trimmed.substring(7);
			lower = trimmed.toLowerCase();
		}
		if (lower.startsWith("discord.gg/") || lower.startsWith("www.discord.gg/")
			|| lower.startsWith("discord.com/invite/") || lower.startsWith("www.discord.com/invite/")
			|| lower.startsWith("discordapp.com/invite/") || lower.startsWith("www.discordapp.com/invite/"))
		{
			trimmed = "https://" + trimmed;
			lower = trimmed.toLowerCase();
		}
		if (lower.startsWith("https://discord.gg/")
			|| lower.startsWith("https://www.discord.gg/")
			|| lower.startsWith("https://discord.com/invite/")
			|| lower.startsWith("https://www.discord.com/invite/")
			|| lower.startsWith("https://discordapp.com/invite/")
			|| lower.startsWith("https://www.discordapp.com/invite/"))
		{
			return trimmed;
		}
		return null;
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
