// 通用加载组件
@Component
export struct LoadingView {
  @Prop message: string = '加载中...'

  build() {
    Column() {
      LoadingProgress()
        .width(48)
        .height(48)
        .color('#667eea')
      Text(this.message)
        .fontSize(14)
        .fontColor('#909399')
        .margin({ top: 12 })
    }
    .width('100%')
    .height('100%')
    .justifyContent(FlexAlign.Center)
  }
}

// 空状态组件
@Component
export struct EmptyView {
  @Prop message: string = '暂无数据'
  @Prop icon: Resource | undefined = undefined

  build() {
    Column() {
      if (this.icon) {
        Image(this.icon)
          .width(64)
          .height(64)
          .fillColor('#C0C4CC')
      }
      Text(this.message)
        .fontSize(14)
        .fontColor('#909399')
        .margin({ top: 12 })
    }
    .width('100%')
    .padding(40)
    .justifyContent(FlexAlign.Center)
  }
}

// 错误状态组件
@Component
export struct ErrorView {
  @Prop message: string = '加载失败'
  @Prop onRetry: () => void = () => {}

  build() {
    Column() {
      Text(this.message)
        .fontSize(14)
        .fontColor('#F56C6C')
      Button('重试')
        .fontSize(13)
        .fontColor(Color.White)
        .backgroundColor('#667eea')
        .borderRadius(16)
        .height(32)
        .margin({ top: 12 })
        .onClick(() => this.onRetry())
    }
    .width('100%')
    .padding(40)
    .justifyContent(FlexAlign.Center)
  }
}

// 卡片列表项组件
@Component
export struct CardListItem {
  @Prop question: string = ''
  @Prop subjectName: string = ''
  @Prop status: number = 0
  @Prop onTap: () => void = () => {}

  build() {
    Row() {
      Column() {
        Text(this.question)
          .fontSize(14)
          .fontColor('#303133')
          .maxLines(2)
          .textOverflow({ overflow: TextOverflow.Ellipsis })
        Row() {
          Text(this.subjectName)
            .fontSize(12)
            .fontColor('#909399')
          if (this.status === 1) {
            Text('已学习')
              .fontSize(10)
              .fontColor('#67C23A')
              .backgroundColor('#F0F9EB')
              .borderRadius(4)
              .padding({ left: 4, right: 4, top: 2, bottom: 2 })
              .margin({ left: 8 })
          }
        }
        .margin({ top: 4 })
      }
      .layoutWeight(1)

      Image($r('sys.symbol.chevron_right'))
        .width(16)
        .height(16)
        .fillColor('#C0C4CC')
    }
    .width('100%')
    .padding(16)
    .backgroundColor(Color.White)
    .borderRadius(12)
    .onClick(() => this.onTap())
  }
}

// 进度条组件
@Component
export struct ProgressBar {
  @Prop value: number = 0
  @Prop total: number = 100
  @Prop color: string = '#667eea'
  @Prop height: number = 8

  build() {
    Column() {
      Row() {
        Stack({ alignContent: Alignment.Start }) {
          Row()
            .width('100%')
            .height(this.height)
            .backgroundColor('#E8E8E8')
            .borderRadius(this.height / 2)
          Row()
            .width(`${this.total > 0 ? (this.value / this.total) * 100 : 0}%`)
            .height(this.height)
            .backgroundColor(this.color)
            .borderRadius(this.height / 2)
        }
        .width('100%')
        .height(this.height)
      }
      .width('100%')
    }
  }
}

// 统计卡片组件
@Component
export struct StatCard {
  @Prop label: string = ''
  @Prop value: string = ''
  @Prop color: string = '#667eea'

  build() {
    Column() {
      Text(this.value)
        .fontSize(28)
        .fontWeight(FontWeight.Bold)
        .fontColor(this.color)
      Text(this.label)
        .fontSize(12)
        .fontColor('#909399')
        .margin({ top: 4 })
    }
    .layoutWeight(1)
    .alignItems(HorizontalAlign.Center)
    .padding(16)
  }
}
