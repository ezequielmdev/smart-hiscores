package com.smarthiscores;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Polygon;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.swing.ImageIcon;

/**
 * Renders crisp 18x12 country flag icons locally in Java2D (zero external HTTP requests)
 * for ISO 3166-1 alpha-2 country codes returned by the Wise Old Man API.
 */
public final class CountryFlagUtil
{
	private static final int W = 18;
	private static final int H = 12;
	private static final Map<String, ImageIcon> CACHE = new ConcurrentHashMap<>();

	private CountryFlagUtil()
	{
	}

	public static ImageIcon getFlagIcon(String countryCode)
	{
		if (countryCode == null || countryCode.trim().isEmpty())
		{
			return null;
		}
		String code = countryCode.trim().toUpperCase(Locale.ROOT);
		return CACHE.computeIfAbsent(code, CountryFlagUtil::renderFlag);
	}

	public static String getCountryDisplayName(String countryCode)
	{
		if (countryCode == null || countryCode.trim().isEmpty())
		{
			return "";
		}
		String code = countryCode.trim().toUpperCase(Locale.ROOT);
		String name = new Locale("", code).getDisplayCountry(Locale.ENGLISH);
		return (name != null && !name.isEmpty() && !name.equals(code)) ? name : code;
	}

	private static ImageIcon renderFlag(String code)
	{
		BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = img.createGraphics();
		try
		{
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

			boolean drawn = drawKnownFlag(g, code);
			if (!drawn)
			{
				// Clean dark badge with 2-letter ISO code for uncommon countries
				g.setColor(new Color(55, 65, 82));
				g.fillRect(0, 0, W, H);
				g.setColor(Color.WHITE);
				g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 8));
				FontMetrics fm = g.getFontMetrics();
				String txt = code.length() > 2 ? code.substring(0, 2) : code;
				int tx = (W - fm.stringWidth(txt)) / 2;
				int ty = (H + fm.getAscent() - 2) / 2;
				g.drawString(txt, tx, ty);
			}

			// Subtle 1px dark border so white stripes stand out cleanly
			g.setColor(new Color(20, 20, 24, 170));
			g.drawRect(0, 0, W - 1, H - 1);
		}
		finally
		{
			g.dispose();
		}
		return new ImageIcon(img);
	}

	private static boolean drawKnownFlag(Graphics2D g, String code)
	{
		switch (code)
		{
			case "BR": // Brazil
				g.setColor(new Color(0, 155, 58));
				g.fillRect(0, 0, W, H);
				Polygon diamond = new Polygon(
					new int[]{ W / 2, W - 2, W / 2, 2 },
					new int[]{ 1, H / 2, H - 1, H / 2 },
					4
				);
				g.setColor(new Color(254, 223, 0));
				g.fillPolygon(diamond);
				g.setColor(new Color(0, 39, 118));
				g.fillOval(6, 3, 6, 6);
				g.setColor(Color.WHITE);
				g.drawLine(7, 6, 11, 6);
				return true;

			case "US": // United States
				g.setColor(Color.WHITE);
				g.fillRect(0, 0, W, H);
				g.setColor(new Color(178, 34, 52));
				for (int y = 0; y < H; y += 2)
				{
					g.fillRect(0, y, W, 1);
				}
				g.setColor(new Color(60, 59, 110));
				g.fillRect(0, 0, 8, 6);
				g.setColor(Color.WHITE);
				g.fillRect(2, 2, 1, 1);
				g.fillRect(5, 2, 1, 1);
				g.fillRect(3, 4, 1, 1);
				return true;

			case "GB":
			case "UK": // United Kingdom
				g.setColor(new Color(1, 33, 105));
				g.fillRect(0, 0, W, H);
				g.setColor(Color.WHITE);
				g.drawLine(0, 0, W - 1, H - 1);
				g.drawLine(0, H - 1, W - 1, 0);
				g.fillRect(7, 0, 4, H);
				g.fillRect(0, 4, W, 4);
				g.setColor(new Color(200, 16, 46));
				g.fillRect(8, 0, 2, H);
				g.fillRect(0, 5, W, 2);
				return true;

			case "CA": // Canada
				g.setColor(new Color(216, 6, 33));
				g.fillRect(0, 0, 5, H);
				g.fillRect(W - 5, 0, 5, H);
				g.setColor(Color.WHITE);
				g.fillRect(5, 0, W - 10, H);
				g.setColor(new Color(216, 6, 33));
				g.fillRect(7, 4, 4, 4);
				g.fillRect(8, 3, 2, 6);
				return true;

			case "NL": // Netherlands
				hTri(g, new Color(174, 28, 40), Color.WHITE, new Color(33, 70, 139));
				return true;

			case "DE": // Germany
				hTri(g, new Color(15, 15, 15), new Color(221, 0, 0), new Color(255, 206, 0));
				return true;

			case "BE": // Belgium
				vTri(g, new Color(15, 15, 15), new Color(253, 218, 36), new Color(239, 51, 64));
				return true;

			case "FR": // France
				vTri(g, new Color(0, 35, 149), Color.WHITE, new Color(237, 41, 57));
				return true;

			case "IT": // Italy
				vTri(g, new Color(0, 146, 70), Color.WHITE, new Color(206, 43, 55));
				return true;

			case "IE": // Ireland
				vTri(g, new Color(22, 155, 98), Color.WHITE, new Color(255, 136, 62));
				return true;

			case "MX": // Mexico
				vTri(g, new Color(0, 104, 71), Color.WHITE, new Color(206, 17, 38));
				g.setColor(new Color(140, 95, 45));
				g.fillOval(7, 4, 4, 4);
				return true;

			case "PE": // Peru
				vTri(g, new Color(217, 16, 35), Color.WHITE, new Color(217, 16, 35));
				return true;

			case "ES": // Spain
				g.setColor(new Color(170, 21, 27));
				g.fillRect(0, 0, W, 3);
				g.fillRect(0, H - 3, W, 3);
				g.setColor(new Color(241, 191, 0));
				g.fillRect(0, 3, W, H - 6);
				return true;

			case "PT": // Portugal
				g.setColor(new Color(0, 102, 0));
				g.fillRect(0, 0, 7, H);
				g.setColor(new Color(255, 0, 0));
				g.fillRect(7, 0, W - 7, H);
				g.setColor(new Color(255, 215, 0));
				g.fillOval(5, 4, 4, 4);
				return true;

			case "AR": // Argentina
				hTri(g, new Color(116, 172, 223), Color.WHITE, new Color(116, 172, 223));
				g.setColor(new Color(246, 180, 14));
				g.fillOval(7, 4, 4, 4);
				return true;

			case "CO": // Colombia
				g.setColor(new Color(252, 209, 22));
				g.fillRect(0, 0, W, 6);
				g.setColor(new Color(0, 56, 147));
				g.fillRect(0, 6, W, 3);
				g.setColor(new Color(206, 17, 38));
				g.fillRect(0, 9, W, 3);
				return true;

			case "VE": // Venezuela
				hTri(g, new Color(252, 209, 22), new Color(0, 36, 125), new Color(207, 20, 43));
				return true;

			case "CL": // Chile
				g.setColor(Color.WHITE);
				g.fillRect(0, 0, W, 6);
				g.setColor(new Color(213, 43, 30));
				g.fillRect(0, 6, W, 6);
				g.setColor(new Color(0, 57, 166));
				g.fillRect(0, 0, 6, 6);
				g.setColor(Color.WHITE);
				g.fillRect(2, 2, 2, 2);
				return true;

			case "SE": // Sweden
				nordicCross(g, new Color(0, 106, 167), new Color(254, 204, 0));
				return true;

			case "FI": // Finland
				nordicCross(g, Color.WHITE, new Color(0, 53, 128));
				return true;

			case "DK": // Denmark
				nordicCross(g, new Color(198, 12, 48), Color.WHITE);
				return true;

			case "NO": // Norway
				nordicCross(g, new Color(186, 12, 47), Color.WHITE);
				g.setColor(new Color(0, 32, 91));
				g.fillRect(5, 0, 2, H);
				g.fillRect(0, 5, W, 2);
				return true;

			case "PL": // Poland
				g.setColor(Color.WHITE);
				g.fillRect(0, 0, W, 6);
				g.setColor(new Color(220, 20, 60));
				g.fillRect(0, 6, W, 6);
				return true;

			case "UA": // Ukraine
				g.setColor(new Color(0, 87, 183));
				g.fillRect(0, 0, W, 6);
				g.setColor(new Color(255, 215, 0));
				g.fillRect(0, 6, W, 6);
				return true;

			case "RU": // Russia
				hTri(g, Color.WHITE, new Color(0, 57, 166), new Color(213, 43, 30));
				return true;

			case "AU":
			case "NZ": // Australia / New Zealand
				g.setColor(new Color(0, 0, 139));
				g.fillRect(0, 0, W, H);
				g.setColor(Color.WHITE);
				g.fillRect(0, 2, 8, 2);
				g.fillRect(3, 0, 2, 6);
				g.setColor(new Color(220, 20, 40));
				g.fillRect(0, 2, 8, 1);
				g.fillRect(3, 0, 1, 6);
				g.setColor(code.equals("AU") ? Color.WHITE : new Color(220, 30, 40));
				g.fillRect(13, 3, 2, 2);
				g.fillRect(12, 8, 2, 2);
				g.fillRect(15, 6, 1, 1);
				return true;

			case "JP": // Japan
				g.setColor(Color.WHITE);
				g.fillRect(0, 0, W, H);
				g.setColor(new Color(188, 0, 45));
				g.fillOval(6, 3, 6, 6);
				return true;

			case "KR": // South Korea
				g.setColor(Color.WHITE);
				g.fillRect(0, 0, W, H);
				g.setColor(new Color(205, 46, 58));
				g.fillArc(6, 3, 6, 6, 0, 180);
				g.setColor(new Color(0, 71, 160));
				g.fillArc(6, 3, 6, 6, 180, 180);
				return true;

			case "CH": // Switzerland
				g.setColor(new Color(213, 43, 30));
				g.fillRect(0, 0, W, H);
				g.setColor(Color.WHITE);
				g.fillRect(7, 2, 4, 8);
				g.fillRect(5, 4, 8, 4);
				return true;

			case "AT": // Austria
				hTri(g, new Color(237, 41, 57), Color.WHITE, new Color(237, 41, 57));
				return true;

			case "EE": // Estonia
				hTri(g, new Color(0, 114, 206), Color.BLACK, Color.WHITE);
				return true;

			case "LT": // Lithuania
				hTri(g, new Color(253, 185, 19), new Color(0, 106, 68), new Color(193, 39, 45));
				return true;

			case "LV": // Latvia
				g.setColor(new Color(158, 48, 57));
				g.fillRect(0, 0, W, H);
				g.setColor(Color.WHITE);
				g.fillRect(0, 5, W, 2);
				return true;

			case "HU": // Hungary
				hTri(g, new Color(205, 42, 62), Color.WHITE, new Color(67, 111, 77));
				return true;

			case "RO": // Romania
				vTri(g, new Color(0, 43, 127), new Color(252, 209, 22), new Color(206, 17, 38));
				return true;

			case "TR": // Turkey
				g.setColor(new Color(227, 10, 23));
				g.fillRect(0, 0, W, H);
				g.setColor(Color.WHITE);
				g.fillOval(4, 3, 6, 6);
				g.setColor(new Color(227, 10, 23));
				g.fillOval(6, 3, 5, 6);
				g.setColor(Color.WHITE);
				g.fillRect(11, 5, 2, 2);
				return true;

			case "CZ": // Czechia
				g.setColor(Color.WHITE);
				g.fillRect(0, 0, W, 6);
				g.setColor(new Color(215, 20, 26));
				g.fillRect(0, 6, W, 6);
				Polygon tri = new Polygon(new int[]{ 0, 8, 0 }, new int[]{ 0, H / 2, H }, 3);
				g.setColor(new Color(17, 69, 126));
				g.fillPolygon(tri);
				return true;

			default:
				return false;
		}
	}

	private static void hTri(Graphics2D g, Color top, Color mid, Color bot)
	{
		g.setColor(top);
		g.fillRect(0, 0, W, 4);
		g.setColor(mid);
		g.fillRect(0, 4, W, 4);
		g.setColor(bot);
		g.fillRect(0, 8, W, 4);
	}

	private static void vTri(Graphics2D g, Color left, Color mid, Color right)
	{
		g.setColor(left);
		g.fillRect(0, 0, 6, H);
		g.setColor(mid);
		g.fillRect(6, 0, 6, H);
		g.setColor(right);
		g.fillRect(12, 0, 6, H);
	}

	private static void nordicCross(Graphics2D g, Color bg, Color cross)
	{
		g.setColor(bg);
		g.fillRect(0, 0, W, H);
		g.setColor(cross);
		g.fillRect(4, 0, 4, H);
		g.fillRect(0, 4, W, 4);
	}
}
