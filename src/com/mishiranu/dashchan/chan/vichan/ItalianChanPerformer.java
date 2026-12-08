package com.mishiranu.dashchan.chan.vichan;

import android.net.Uri;
import chan.content.ChanPerformer;
import chan.content.InvalidResponseException;
import chan.content.model.Board;
import chan.content.model.BoardCategory;
import chan.content.model.Posts;
import chan.http.HttpException;
import chan.http.HttpRequest;
import chan.http.HttpResponse;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Element;

public class ItalianChanPerformer extends ChanPerformer {
	@Override
	public ReadBoardsResult onReadBoards(ReadBoardsData data) throws HttpException, InvalidResponseException {
		ItalianChanLocator locator = ItalianChanLocator.get(this);
		Uri home = locator.buildPath();
		HttpResponse response = new HttpRequest(home, data).perform();
		LinkedHashMap<String, Board> boards = new LinkedHashMap<>();
		for (Element link : Jsoup.parse(response.readString(), home.toString()).select("a[href][title]")) {
			Uri uri = Uri.parse(link.absUrl("href"));
			if (locator.isBoardUri(uri) && uri.getPathSegments().size() == 1) {
				String name = locator.getBoardName(uri);
				boards.putIfAbsent(name, new Board(name, link.attr("title")));
			}
		}
		if (boards.isEmpty()) throw new InvalidResponseException();
		return new ReadBoardsResult(new BoardCategory("", new ArrayList<>(boards.values())));
	}

	@Override
	public ReadThreadsResult onReadThreads(ReadThreadsData data) throws HttpException, InvalidResponseException {
		ItalianChanLocator locator = ItalianChanLocator.get(this);
		HttpResponse response = new HttpRequest(locator.createThreadsApiUri(data.boardName, data.pageNumber), data)
				.setValidator(data.validator).perform();
		try {
			ArrayList<Posts> threads = new ArrayList<>();
			String body = response.readString();
			if (data.isCatalog()) {
				JSONArray pages = new JSONArray(body);
				for (int i = 0; i < pages.length(); i++) {
					JSONArray entries = pages.getJSONObject(i).getJSONArray("threads");
					for (int j = 0; j < entries.length(); j++) {
						threads.add(VichanModelMapper.readCatalogEntry(entries.getJSONObject(j), locator,
								data.boardName, ItalianChanLocator::resolveMedia));
					}
				}
				if (pages.length() > 0) ItalianChanConfiguration.get(this).storePagesCount(data.boardName, pages.length());
			} else {
				JSONArray entries = new JSONObject(body).getJSONArray("threads");
				for (int i = 0; i < entries.length(); i++) {
					threads.add(VichanModelMapper.readPreview(entries.getJSONObject(i).getJSONArray("posts"), locator,
							data.boardName, ItalianChanLocator::resolveMedia));
				}
			}
			return new ReadThreadsResult(threads).setValidator(response.getValidator());
		} catch (JSONException e) {
			throw new InvalidResponseException(e);
		}
	}

	@Override
	public ReadPostsResult onReadPosts(ReadPostsData data) throws HttpException, InvalidResponseException {
		ItalianChanLocator locator = ItalianChanLocator.get(this);
		HttpResponse response = new HttpRequest(locator.createThreadApiUri(data.boardName, data.threadNumber), data)
				.setValidator(data.validator).perform();
		try {
			JSONArray posts = new JSONObject(response.readString()).getJSONArray("posts");
			return new ReadPostsResult(VichanModelMapper.readPosts(posts, locator, data.boardName,
					data.threadNumber, ItalianChanLocator::resolveMedia))
					.setFullThread(true).setValidator(response.getValidator());
		} catch (JSONException e) {
			throw new InvalidResponseException(e);
		}
	}
}
