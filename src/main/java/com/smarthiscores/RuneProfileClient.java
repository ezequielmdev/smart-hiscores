package com.smarthiscores;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.awt.Color;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import javax.inject.Inject;
import javax.inject.Singleton;
import lombok.extern.slf4j.Slf4j;
import net.runelite.api.gameval.ItemID;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.game.ItemManager;
import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

@Slf4j
@Singleton
public class RuneProfileClient
{
	private static final String BASE_URL = "https://api.runeprofile.com/v1/accounts/";
	private static final String USER_AGENT = "SmartHiscores-RuneLite-Plugin";
	private static final long CACHE_TTL_MS = 120_000L;

	private static final String[] CA_TIER_NAMES = { "Easy", "Medium", "Hard", "Elite", "Master", "Grandmaster" };

	private final OkHttpClient okHttpClient;
	private final Gson gson;
	private final ItemManager itemManager;
	private final ClientThread clientThread;
	private final Map<String, CachedProfile> cache = new java.util.concurrent.ConcurrentHashMap<>();

	private static class CachedProfile
	{
		private final RuneProfileData data;
		private final long fetchedAt;

		private CachedProfile(RuneProfileData data, long fetchedAt)
		{
			this.data = data;
			this.fetchedAt = fetchedAt;
		}
	}

	@Inject
	public RuneProfileClient(
		OkHttpClient okHttpClient,
		Gson gson,
		ItemManager itemManager,
		ClientThread clientThread)
	{
		this.okHttpClient = okHttpClient;
		this.gson = gson;
		this.itemManager = itemManager;
		this.clientThread = clientThread;
	}

	public CompletableFuture<RuneProfileData> fetchProfileAsync(String username)
	{
		String key = username.trim().toLowerCase();
		CachedProfile cached = cache.get(key);
		if (cached != null && (System.currentTimeMillis() - cached.fetchedAt) < CACHE_TTL_MS)
		{
			return CompletableFuture.completedFuture(cached.data);
		}

		String encoded = URLEncoder.encode(username.trim(), StandardCharsets.UTF_8).replace("+", "%20");
		// Use /full (1 single request for account, clan, CA, CLog, Pets, Quests, Diaries!) + /activities
		CompletableFuture<JsonObject> fullFuture = fetchJsonAsync(BASE_URL + encoded + "/full");
		CompletableFuture<JsonObject> actFuture = fetchJsonAsync(BASE_URL + encoded + "/activities");

		return CompletableFuture.allOf(fullFuture, actFuture).thenCompose(v -> {
			JsonObject fullJson = fullFuture.join();
			JsonObject actJson = actFuture.join();

			if (fullJson == null && actJson == null)
			{
				return CompletableFuture.completedFuture(RuneProfileData.notFound());
			}

			CompletableFuture<RuneProfileData> resultFuture = new CompletableFuture<>();
			clientThread.invokeLater(() -> {
				try
				{
					RuneProfileData parsed = buildData(fullJson, actJson);
					if (parsed.isFound())
					{
						cache.put(key, new CachedProfile(parsed, System.currentTimeMillis()));
					}
					resultFuture.complete(parsed);
				}
				catch (Exception ex)
				{
					log.debug("Failed to parse RuneProfile data for {}", username, ex);
					resultFuture.complete(RuneProfileData.notFound());
				}
			});
			return resultFuture;
		});
	}

	private CompletableFuture<JsonObject> fetchJsonAsync(String url)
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
				log.debug("RuneProfile request failed for {}: {}", url, e.getMessage());
				future.complete(null);
			}

			@Override
			public void onResponse(Call call, Response response)
			{
				try (Response res = response)
				{
					if (!res.isSuccessful())
					{
						future.complete(null);
						return;
					}
					ResponseBody body = res.body();
					if (body == null)
					{
						future.complete(null);
						return;
					}
					JsonObject obj = gson.fromJson(body.charStream(), JsonObject.class);
					future.complete(obj);
				}
				catch (Exception ex)
				{
					log.debug("RuneProfile JSON parse error for {}: {}", url, ex.getMessage());
					future.complete(null);
				}
			}
		});
		return future;
	}

	private RuneProfileData buildData(JsonObject accountJson, JsonObject actJson)
	{
		JsonObject clogJson = (accountJson != null && accountJson.has("collectionLog") && accountJson.get("collectionLog").isJsonObject())
			? accountJson.getAsJsonObject("collectionLog") : null;
		JsonArray questsArr = (accountJson != null && accountJson.has("quests") && accountJson.get("quests").isJsonArray())
			? accountJson.getAsJsonArray("quests") : null;
		String officialUsername = (accountJson != null) ? getString(accountJson, "username", null) : null;
		String accountTypeKey = null;
		String accountTypeName = null;
		String clanName = null;
		String clanTitle = null;

		if (accountJson != null && accountJson.has("accountType") && accountJson.get("accountType").isJsonObject())
		{
			JsonObject at = accountJson.getAsJsonObject("accountType");
			accountTypeKey = getString(at, "key", null);
			accountTypeName = getString(at, "name", null);
		}

		if (accountJson != null && accountJson.has("clan") && accountJson.get("clan").isJsonObject())
		{
			JsonObject clan = accountJson.getAsJsonObject("clan");
			clanName = getString(clan, "name", null);
			clanTitle = getString(clan, "title", null);
		}

		int clogObtained = 0;
		int clogTotal = 0;
		long totalVerifiedBossGp = 0L;
		long totalVerifiedAllGp = 0L;
		Map<String, RuneProfileData.BossDropSummary> bossDropsByName = new HashMap<>();
		List<RuneProfileData.ObtainedDrop> allValuableDrops = new ArrayList<>();
		int petsObtained = 0;
		int petsTotal = 0;
		List<RuneProfileData.ObtainedDrop> obtainedPets = new ArrayList<>();

		if (clogJson != null)
		{
			clogObtained = getInt(clogJson, "obtained", 0);
			clogTotal = getInt(clogJson, "total", 0);

			JsonArray tabs = clogJson.has("tabs") && clogJson.get("tabs").isJsonArray()
				? clogJson.getAsJsonArray("tabs") : null;

			if (tabs != null)
			{
				// First pass: collect all official Pet item IDs from the "All Pets" page
				Set<Integer> allPetIds = new HashSet<>();
				for (JsonElement tabEl : tabs)
				{
					if (!tabEl.isJsonObject())
					{
						continue;
					}
					JsonArray pages = tabEl.getAsJsonObject().has("pages") && tabEl.getAsJsonObject().get("pages").isJsonArray()
						? tabEl.getAsJsonObject().getAsJsonArray("pages") : null;
					if (pages == null)
					{
						continue;
					}
					for (JsonElement pageEl : pages)
					{
						if (pageEl.isJsonObject() && "All Pets".equalsIgnoreCase(getString(pageEl.getAsJsonObject(), "name", "")))
						{
							JsonArray items = pageEl.getAsJsonObject().getAsJsonArray("items");
							if (items != null)
							{
								for (JsonElement itemEl : items)
								{
									if (itemEl.isJsonObject())
									{
										int pid = getInt(itemEl.getAsJsonObject(), "id", -1);
										if (pid > 0)
										{
											allPetIds.add(pid);
										}
									}
								}
							}
						}
					}
				}

				for (JsonElement tabEl : tabs)
				{
					if (!tabEl.isJsonObject())
					{
						continue;
					}
					JsonObject tab = tabEl.getAsJsonObject();
					String tabName = getString(tab, "name", "");
					boolean isBossOrRaidTab = tabName.equalsIgnoreCase("Bosses") || tabName.equalsIgnoreCase("Raids");

					JsonArray pages = tab.has("pages") && tab.get("pages").isJsonArray()
						? tab.getAsJsonArray("pages") : null;
					if (pages == null)
					{
						continue;
					}

					for (JsonElement pageEl : pages)
					{
						if (!pageEl.isJsonObject())
						{
							continue;
						}
						JsonObject page = pageEl.getAsJsonObject();
						String pageName = getString(page, "name", "");
						int pageObt = getInt(page, "obtained", 0);
						int pageTot = getInt(page, "total", 0);

						JsonArray items = page.has("items") && page.get("items").isJsonArray()
							? page.getAsJsonArray("items") : null;
						if (items == null)
						{
							continue;
						}

						long pageGp = 0L;
						String pagePetName = null;
						int pagePetQty = -1;
						List<RuneProfileData.ObtainedDrop> pageDrops = new ArrayList<>();
						List<RuneProfileData.ObtainedDrop> missingDrops = new ArrayList<>();

						for (JsonElement itemEl : items)
						{
							if (!itemEl.isJsonObject())
							{
								continue;
							}
							JsonObject item = itemEl.getAsJsonObject();
							int qty = getInt(item, "quantity", 0);
							int id = getInt(item, "id", -1);
							String itemName = getString(item, "name", "Item");
							long price = resolveItemPrice(id, itemName);

							if (allPetIds.contains(id) && !"All Pets".equalsIgnoreCase(pageName))
							{
								pagePetName = itemName;
								pagePetQty = qty;
							}

							if (qty <= 0)
							{
								if (price > 0)
								{
									missingDrops.add(RuneProfileData.ObtainedDrop.builder()
										.itemId(id)
										.itemName(itemName)
										.quantity(0)
										.unitPrice(price)
										.totalValue(price)
										.sourcePage(pageName)
										.build());
								}
								continue;
							}

							long totalVal = price * qty;
							pageGp += totalVal;
							totalVerifiedAllGp += totalVal;

							RuneProfileData.ObtainedDrop drop = RuneProfileData.ObtainedDrop.builder()
								.itemId(id)
								.itemName(itemName)
								.quantity(qty)
								.unitPrice(price)
								.totalValue(totalVal)
								.sourcePage(pageName)
								.build();
							pageDrops.add(drop);

							if (totalVal > 0 && (isBossOrRaidTab || price >= 600_000_000L))
							{
								allValuableDrops.add(drop);
							}
						}

						pageDrops.sort(Comparator.comparingLong(RuneProfileData.ObtainedDrop::getTotalValue).reversed());
						missingDrops.sort(Comparator.comparingLong(RuneProfileData.ObtainedDrop::getUnitPrice).reversed());

						if (isBossOrRaidTab)
						{
							totalVerifiedBossGp += pageGp;
						}

						if (pageName.equalsIgnoreCase("All Pets"))
						{
							petsObtained = pageObt;
							petsTotal = pageTot;
							obtainedPets = new ArrayList<>(pageDrops);
							obtainedPets.sort(Comparator.comparing(RuneProfileData.ObtainedDrop::getItemName));
						}

						RuneProfileData.BossDropSummary summary = RuneProfileData.BossDropSummary.builder()
							.pageName(pageName)
							.obtained(pageObt)
							.total(pageTot)
							.totalValueGp(pageGp)
							.petName(pagePetName)
							.petQuantity(pagePetQty)
							.drops(pageDrops)
							.missingDrops(missingDrops)
							.build();

						registerBossPageAliases(bossDropsByName, pageName, summary);
					}
				}
			}
		}

		Map<Integer, RuneProfileData.ObtainedDrop> dedup = new HashMap<>();
		for (RuneProfileData.ObtainedDrop d : allValuableDrops)
		{
			dedup.merge(d.getItemId(), d, (a, b) -> a.getTotalValue() >= b.getTotalValue() ? a : b);
		}
		List<RuneProfileData.ObtainedDrop> topDrops = new ArrayList<>(dedup.values());
		topDrops.sort(Comparator.comparingLong(RuneProfileData.ObtainedDrop::getTotalValue).reversed());
		if (topDrops.size() > 15)
		{
			topDrops = topDrops.subList(0, 15);
		}

		// Parse Combat Achievements from accountJson
		boolean caFound = false;
		int caCompleted = 0;
		int caTotal = 0;
		int caPoints = 0;
		List<RuneProfileData.CaTierProgress> caTiers = new ArrayList<>();

		if (accountJson != null && accountJson.has("combatAchievements") && accountJson.get("combatAchievements").isJsonArray())
		{
			caFound = true;
			JsonArray arr = accountJson.getAsJsonArray("combatAchievements");
			for (JsonElement el : arr)
			{
				if (!el.isJsonObject())
				{
					continue;
				}
				JsonObject t = el.getAsJsonObject();
				int id = getInt(t, "id", 0);
				String name = getString(t, "name", "");
				int comp = getInt(t, "completed", 0);
				int tot = getInt(t, "total", 0);

				caCompleted += comp;
				caTotal += tot;
				caPoints += comp * Math.max(1, id);

				caTiers.add(RuneProfileData.CaTierProgress.builder()
					.id(id)
					.name(name)
					.completed(comp)
					.total(tot)
					.itemId(RuneProfileData.tierItemIdFor(id))
					.color(RuneProfileData.tierColorFor(id))
					.build());
			}
		}

		// Dynamic official OSRS point thresholds from tier totals
		int unlockedTierId = 0;
		if (caFound && !caTiers.isEmpty())
		{
			caTiers.sort(Comparator.comparingInt(RuneProfileData.CaTierProgress::getId));
			int cumulativeThreshold = 0;
			for (RuneProfileData.CaTierProgress tier : caTiers)
			{
				int weight = Math.max(1, tier.getId());
				cumulativeThreshold += tier.getTotal() * weight;
				if (caPoints >= cumulativeThreshold)
				{
					unlockedTierId = tier.getId();
				}
			}
		}

		String caTierName = unlockedTierId > 0 ? CA_TIER_NAMES[unlockedTierId - 1] : "None";
		int caTierItemId = RuneProfileData.tierItemIdFor(unlockedTierId);
		Color caTierColor = RuneProfileData.tierColorFor(unlockedTierId);

		// Parse Latest Drop & Latest CA from /activities
		RuneProfileData.LatestDrop latestDrop = null;
		RuneProfileData.LatestCa latestCa = null;

		if (actJson != null && actJson.has("activities") && actJson.get("activities").isJsonArray())
		{
			JsonArray acts = actJson.getAsJsonArray("activities");
			for (JsonElement el : acts)
			{
				if (!el.isJsonObject())
				{
					continue;
				}
				JsonObject act = el.getAsJsonObject();
				String type = getString(act, "type", "");
				String dateText = formatDate(getString(act, "createdAt", ""));
				JsonObject data = act.has("data") && act.get("data").isJsonObject()
					? act.getAsJsonObject("data") : null;
				JsonObject enriched = act.has("enriched") && act.get("enriched").isJsonObject()
					? act.getAsJsonObject("enriched") : null;

				if (latestDrop == null && ("valuable_drop".equals(type) || "new_item_obtained".equals(type)) && data != null)
				{
					int itemId = getInt(data, "itemId", -1);
					long value = getLong(data, "value", 0L);
					if (value <= 0 && itemId > 0)
					{
						value = Math.max(0L, itemManager.getItemPrice(itemId));
					}
					String itemName = (enriched != null) ? getString(enriched, "itemName", "Drop") : "Drop";
					latestDrop = RuneProfileData.LatestDrop.builder()
						.itemId(itemId)
						.itemName(itemName)
						.valueGp(value)
						.dateText(dateText)
						.build();
				}

				if (latestCa == null && "combat_achievement_task_completed".equals(type) && enriched != null)
				{
					String taskName = getString(enriched, "taskName", "CA Task");
					String tierName = getString(enriched, "tierName", "");
					int tid = RuneProfileData.tierIdByName(tierName);
					latestCa = RuneProfileData.LatestCa.builder()
						.taskName(taskName)
						.tierName(tierName)
						.tierItemId(RuneProfileData.tierItemIdFor(tid))
						.tierColor(RuneProfileData.tierColorFor(tid))
						.dateText(dateText)
						.build();
				}

				if (latestDrop != null && latestCa != null)
				{
					break;
				}
			}
		}

		// Quests (count ONLY official free + members quests, excluding miniquests!)
		int questsCompleted = 0;
		int questsTotal = 0;
		int questPointsEarned = 0;
		int questPointsTotal = 0;
		int diariesCompleted = 0;
		int diariesTotal = 0;
		List<RuneProfileData.DiaryProgress> diaries = new ArrayList<>();

		if (questsArr != null)
		{
			for (JsonElement el : questsArr)
			{
				if (!el.isJsonObject())
				{
					continue;
				}
				JsonObject q = el.getAsJsonObject();
				String qType = getString(q, "type", "");
				if ("free".equalsIgnoreCase(qType) || "members".equalsIgnoreCase(qType))
				{
					questsTotal++;
					int pts = getInt(q, "points", 0);
					questPointsTotal += pts;
					if ("finished".equalsIgnoreCase(getString(q, "state", "")))
					{
						questsCompleted++;
						questPointsEarned += pts;
					}
				}
			}
		}
		if (accountJson != null && accountJson.has("achievementDiaries") && accountJson.get("achievementDiaries").isJsonArray())
		{
			for (JsonElement el : accountJson.getAsJsonArray("achievementDiaries"))
			{
				if (el.isJsonObject())
				{
					JsonObject d = el.getAsJsonObject();
					String area = getString(d, "area", "");
					int comp = 0;
					int tot = 0;
					if (d.has("tiers") && d.get("tiers").isJsonArray())
					{
						for (JsonElement tierEl : d.getAsJsonArray("tiers"))
						{
							if (tierEl.isJsonObject())
							{
								JsonObject t = tierEl.getAsJsonObject();
								comp += getInt(t, "completed", 0);
								tot += getInt(t, "total", 0);
							}
						}
					}
					else
					{
						comp = getInt(d, "completed", 0);
						tot = getInt(d, "total", 0);
					}
					diariesCompleted += comp;
					diariesTotal += tot;
					diaries.add(RuneProfileData.DiaryProgress.builder()
						.area(area)
						.completed(comp)
						.total(tot)
						.build());
				}
			}
			diaries.sort(Comparator.comparing(RuneProfileData.DiaryProgress::getArea));
		}

		return RuneProfileData.builder()
			.found(true)
			.username(officialUsername)
			.accountTypeKey(accountTypeKey)
			.accountTypeName(accountTypeName)
			.clanName(clanName)
			.clanTitle(clanTitle)
			.clogObtained(clogObtained)
			.clogTotal(clogTotal)
			.totalVerifiedBossGp(totalVerifiedBossGp)
			.totalVerifiedAllGp(totalVerifiedAllGp)
			.bossDropsByName(bossDropsByName)
			.topDrops(topDrops)
			.petsObtained(petsObtained)
			.petsTotal(petsTotal)
			.pets(obtainedPets)
			.questsCompleted(questsCompleted)
			.questsTotal(questsTotal)
			.questPointsEarned(questPointsEarned)
			.questPointsTotal(questPointsTotal)
			.diariesCompleted(diariesCompleted)
			.diariesTotal(diariesTotal)
			.diaries(diaries)
			.caFound(caFound)
			.caCompleted(caCompleted)
			.caTotal(caTotal)
			.caPoints(caPoints)
			.caTierName(caTierName)
			.caTierItemId(caTierItemId)
			.caTierColor(caTierColor)
			.caTiers(caTiers)
			.latestDrop(latestDrop)
			.latestCa(latestCa)
			.build();
	}

	/**
	 * Returns live GE price, falling back to the tradeable finished-item value for
	 * untradeable boss uniques (DT2 ring vestiges, Soulreaper axe pieces, Bludgeon/Brimstone/Noxious pieces).
	 */
	private long resolveItemPrice(int id, String itemName)
	{
		long direct = (id > 0) ? Math.max(0L, itemManager.getItemPrice(id)) : 0L;
		if (direct > 0 || itemName == null)
		{
			return direct;
		}
		String lower = itemName.toLowerCase(Locale.ROOT).trim();
		switch (lower)
		{
			case "ultor vestige":
				return Math.max(0L, itemManager.getItemPrice(ItemID.ULTOR_RING));
			case "bellator vestige":
				return Math.max(0L, itemManager.getItemPrice(ItemID.BELLATOR_RING));
			case "venator vestige":
				return Math.max(0L, itemManager.getItemPrice(ItemID.VENATOR_RING));
			case "magus vestige":
				return Math.max(0L, itemManager.getItemPrice(ItemID.MAGUS_RING));
			case "executioner's axe head":
			case "eye of the duke":
			case "leviathan's lure":
			case "siren's staff":
				return Math.max(0L, itemManager.getItemPrice(ItemID.SOULREAPER)) / 4L;
			case "bludgeon spine":
			case "bludgeon claw":
			case "bludgeon axon":
				return Math.max(0L, itemManager.getItemPrice(ItemID.ABYSSAL_BLUDGEON)) / 3L;
			case "hydra's eye":
			case "hydra's fang":
			case "hydra's heart":
				return Math.max(0L, itemManager.getItemPrice(ItemID.BRIMSTONE_RING)) / 3L;
			case "noxious point":
			case "noxious blade":
			case "noxious pommel":
				return Math.max(0L, itemManager.getItemPrice(ItemID.NOXIOUS_HALBERD)) / 3L;
			default:
				return 0L;
		}
	}

	private static String formatDate(String iso)
	{
		if (iso == null || iso.length() < 10)
		{
			return "";
		}
		return iso.substring(0, 10);
	}

	private static void registerBossPageAliases(
		Map<String, RuneProfileData.BossDropSummary> map,
		String pageName,
		RuneProfileData.BossDropSummary summary)
	{
		String norm = LiveSessionTracker.normalize(pageName);
		map.put(norm, summary);

		if (norm.equals("the nightmare"))
		{
			map.put("nightmare", summary);
			map.put("phosanis nightmare", summary);
		}
		else if (norm.equals("barrows"))
		{
			map.put("barrows chests", summary);
		}
		else if (norm.equals("moons of peril"))
		{
			map.put("lunar chests", summary);
		}
		else if (norm.equals("fortis colosseum"))
		{
			map.put("sol heredit", summary);
		}
		else if (norm.equals("the inferno"))
		{
			map.put("tzkal-zuk", summary);
		}
		else if (norm.equals("the fight caves"))
		{
			map.put("tztok-jad", summary);
		}
		else if (norm.equals("the gauntlet"))
		{
			map.put("the corrupted gauntlet", summary);
		}
		else if (norm.equals("chambers of xeric"))
		{
			map.put("chambers of xeric: challenge mode", summary);
		}
		else if (norm.equals("theatre of blood"))
		{
			map.put("theatre of blood: hard mode", summary);
		}
		else if (norm.equals("tombs of amascut"))
		{
			map.put("tombs of amascut: expert mode", summary);
		}
		else if (norm.equals("callisto and artio"))
		{
			map.put("callisto", summary);
			map.put("artio", summary);
		}
		else if (norm.equals("venenatis and spindel"))
		{
			map.put("venenatis", summary);
			map.put("spindel", summary);
		}
		else if (norm.equals("vetion and calvarion"))
		{
			map.put("vetion", summary);
			map.put("calvarion", summary);
		}
		else if (norm.equals("dagannoth kings"))
		{
			map.put("dagannoth rex", summary);
			map.put("dagannoth prime", summary);
			map.put("dagannoth supreme", summary);
		}
		else if (norm.equals("royal titans"))
		{
			map.put("the royal titans", summary);
		}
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

	private static long getLong(JsonObject obj, String key, long def)
	{
		if (obj.has(key) && !obj.get(key).isJsonNull())
		{
			try
			{
				return obj.get(key).getAsLong();
			}
			catch (Exception ignored)
			{
			}
		}
		return def;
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
