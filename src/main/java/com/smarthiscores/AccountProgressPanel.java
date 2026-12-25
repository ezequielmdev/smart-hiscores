package com.smarthiscores;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.ColorScheme;
import net.runelite.client.ui.FontManager;
import net.runelite.client.util.QuantityFormatter;

/**
 * Displays real OSRS account completion progress bars (Max Cape, Combat Achievements,
 * Collection Log, Pets, Quests, and Achievement Diaries).
 */
public class AccountProgressPanel extends JPanel
{
	public AccountProgressPanel()
	{
		setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
		setBackground(ColorScheme.DARKER_GRAY_COLOR);
		setBorder(new EmptyBorder(5, 6, 5, 6));
		setAlignmentX(Component.LEFT_ALIGNMENT);
	}

	public void updateProgress(int totalLevel, int maxTotalLevel, int nativeClog, RuneProfileData rp)
	{
		removeAll();

		// 1. Max Cape (Skills)
		addBar("Max Cape", totalLevel, maxTotalLevel, new Color(255, 209, 82));

		boolean hasRp = rp != null && rp.isFound();

		// 2. Combat Achievements
		if (hasRp && rp.isCaFound() && rp.getCaTotal() > 0)
		{
			addBar("Combat Ach.", rp.getCaCompleted(), rp.getCaTotal(), rp.getCaTierColor());
		}

		// 3. Collection Log
		if (hasRp && rp.getClogTotal() > 0)
		{
			addBar("Collection Log", rp.getClogObtained(), rp.getClogTotal(), new Color(235, 165, 65));
		}
		else if (nativeClog > 0)
		{
			addBar("Collection Log", nativeClog, 1738, new Color(235, 165, 65));
		}

		// 4. Pets
		if (hasRp && rp.getPetsTotal() > 0)
		{
			addBar("Pets", rp.getPetsObtained(), rp.getPetsTotal(), new Color(92, 200, 255));
		}

		// 5. Quests
		if (hasRp && rp.getQuestsTotal() > 0)
		{
			addBar("Quests", rp.getQuestsCompleted(), rp.getQuestsTotal(), new Color(100, 175, 255));
		}

		// 6. Achievement Diaries
		if (hasRp && rp.getDiariesTotal() > 0)
		{
			addBar("Diaries", rp.getDiariesCompleted(), rp.getDiariesTotal(), new Color(80, 225, 120));
		}

		revalidate();
		repaint();
	}

	private void addBar(String label, int current, int total, Color barColor)
	{
		double ratio = (total > 0) ? Math.min(1.0, Math.max(0.0, (double) current / total)) : 0.0;
		int displayPct = (current >= total && total > 0) ? 100 : Math.min(99, (int) Math.floor(ratio * 100.0));

		JPanel block = new JPanel();
		block.setLayout(new BoxLayout(block, BoxLayout.Y_AXIS));
		block.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		block.setAlignmentX(Component.LEFT_ALIGNMENT);

		JPanel header = new JPanel(new BorderLayout(4, 0));
		header.setBackground(ColorScheme.DARKER_GRAY_COLOR);
		header.setAlignmentX(Component.LEFT_ALIGNMENT);

		JLabel nameLbl = new JLabel(label);
		nameLbl.setForeground(Color.LIGHT_GRAY);
		nameLbl.setFont(FontManager.getRunescapeSmallFont());

		String valStr = QuantityFormatter.formatNumber(current) + "/" + QuantityFormatter.formatNumber(total)
			+ " (" + displayPct + "%)";
		JLabel valLbl = new JLabel(valStr);
		valLbl.setForeground(current >= total && total > 0 ? new Color(80, 225, 120) : Color.WHITE);
		valLbl.setFont(FontManager.getRunescapeSmallFont());

		header.add(nameLbl, BorderLayout.WEST);
		header.add(valLbl, BorderLayout.EAST);

		ProgressBarTrack track = new ProgressBarTrack(ratio, barColor);
		track.setAlignmentX(Component.LEFT_ALIGNMENT);

		block.add(header);
		block.add(Box.createVerticalStrut(2));
		block.add(track);
		add(block);
		add(Box.createVerticalStrut(5));
	}

	private static class ProgressBarTrack extends JPanel
	{
		private final double ratio;
		private final Color fillColor;

		private ProgressBarTrack(double ratio, Color fillColor)
		{
			this.ratio = ratio;
			this.fillColor = fillColor;
			setPreferredSize(new Dimension(100, 7));
			setMaximumSize(new Dimension(Integer.MAX_VALUE, 7));
			setOpaque(false);
		}

		@Override
		protected void paintComponent(Graphics g)
		{
			super.paintComponent(g);
			Graphics2D g2 = (Graphics2D) g.create();
			try
			{
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				int w = getWidth();
				int h = getHeight();
				g2.setColor(ColorScheme.DARK_GRAY_COLOR);
				g2.fillRoundRect(0, 0, w, h, 4, 4);

				int fillW = (int) Math.round(w * ratio);
				if (fillW > 0)
				{
					g2.setColor(fillColor);
					g2.fillRoundRect(0, 0, Math.max(4, fillW), h, 4, 4);
				}
			}
			finally
			{
				g2.dispose();
			}
		}
	}
}
