function googleLogin() {
    const queryString = window.location.search;
    console.log(queryString);
    const urlParams = new URLSearchParams(queryString);
    const appid = urlParams.get('appid');
    console.log(appid);

    let loginURL = "https://accounts.google.com/o/oauth2/v2/auth?" +
        "scope=https://www.googleapis.com/auth/userinfo.email https://www.googleapis.com/auth/drive.metadata.readonly https://www.googleapis.com/auth/drive&" +
        "include_granted_scopes=true&" +
        "response_type=code&" +
        "access_type=offline&" +
        "state=" + appid + "&" +
        "redirect_uri=" + window.location.origin + "/callback.html&" +
        "prompt=consent&" +
        "client_id=870977603734-uvb9g8immg5me88uphv8uorg0ovejnjq.apps.googleusercontent.com"

    if (appid) window.open(loginURL, "_self")
}