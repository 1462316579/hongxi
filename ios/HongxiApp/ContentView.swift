import SwiftUI

struct ContentView: View {
    var body: some View {
        TabView {
            Text("首页")
                .tabItem {
                    Image(systemName: "house")
                    Text("首页")
                }

            Text("短剧")
                .tabItem {
                    Image(systemName: "play.rectangle")
                    Text("短剧")
                }

            Text("小说")
                .tabItem {
                    Image(systemName: "book")
                    Text("小说")
                }

            Text("漫画")
                .tabItem {
                    Image(systemName: "photo.on.rectangle")
                    Text("漫画")
                }

            Text("我的")
                .tabItem {
                    Image(systemName: "person")
                    Text("我的")
                }
        }
    }
}

#Preview {
    ContentView()
}
